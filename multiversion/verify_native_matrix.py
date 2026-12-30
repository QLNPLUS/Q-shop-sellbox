"""Clean normal-wrapper checks for all SellBox targets with the verified paired current QShop.
No publishing, no dependency version changes and no source or artifact copied from a QA run.
"""
import argparse,concurrent.futures,hashlib,json,os,re,shutil,subprocess,threading,time,zipfile
from pathlib import Path
from verify_projection import ROOT,HERE,RELS,routing
BASELINE_SHA="d82eb074ea2b48cb867887c9828ca684030f1764b1b3fc04f8a033c01774f436"
CORE_SUMMARY_SHA="def4e05725264befa2fadd98b650e41771fa3ce1a3ccd8497147397da11cfc99"
FIRST=["fabric-1.20.1","fabric-1.21.1","forge-1.20.1","neoforge-1.21.1","neoforge-26.1.2","fabric-26.1.2"]
def hashfile(p,algo="sha256"):
 with p.open("rb") as f:return hashlib.file_digest(f,algo).hexdigest()
def unique(root,version):
 out=[p for p in (root/"build/libs").glob("*.jar") if p.name.endswith("-"+version+".jar") and not any(x in p.name for x in ("-sources","-dev","-javadoc","-api"))]
 assert len(out)==1,(root,out)
 return out[0]
def compare(p,q,node):
 def rows(f):
  with zipfile.ZipFile(f) as z:
   assert z.testzip() is None
   names=[x.filename for x in z.infolist() if not x.is_dir()];assert len(names)==len(set(names))
   return {n:z.read(n) for n in names}
 a,b=rows(p),rows(q);raw=sorted(n for n in a.keys()&b.keys() if a[n]!=b[n]);normalized=[]
 if node in {"forge-1.20.1","neoforge-1.21.1","neoforge-26.1.2"} and "META-INF/MANIFEST.MF" in raw:
  key="META-INF/MANIFEST.MF";rx=re.compile(br"(?m)^Implementation-Timestamp: [0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}[+-][0-9]{4}(?=\r?$)")
  an,ac=rx.subn(b"Implementation-Timestamp: <volatile build time>",a[key]);bn,bc=rx.subn(b"Implementation-Timestamp: <volatile build time>",b[key])
  if ac==bc==1 and an==bn:a[key],b[key]=an,bn;normalized.append("META-INF/MANIFEST.MF: Implementation-Timestamp only")
 if node=="fabric-1.21.1" and "META-INF/MANIFEST.MF" in raw:
  # Exact, separately reviewed compatibility repair to match the current QShop 2.4.3
  # native remap tooling. Do not normalize any other metadata or product bytes.
  key="META-INF/MANIFEST.MF"
  changes=[(b"Fabric-Loom-Mixin-Remap-Type: mixin",b"Fabric-Loom-Mixin-Remap-Type: static"),(b"Fabric-Gradle-Version: 8.12",b"Fabric-Gradle-Version: 9.6.1"),(b"Fabric-Loom-Version: 1.10.5",b"Fabric-Loom-Version: 1.17.21"),(b"Fabric-Tiny-Remapper-Version: 0.11.1",b"Fabric-Tiny-Remapper-Version: 0.14.0")]
  expected=b[key]
  for old,new in changes:
   assert expected.count(old)==a[key].count(new)==1,(node,old,new)
   expected=expected.replace(old,new)
  if expected==a[key]:
   b[key]=expected
   normalized.extend("META-INF/MANIFEST.MF: "+old.decode()+" -> "+new.decode() for old,new in changes)
 return {"wholeSHA256":hashfile(p),"baselineSHA256":hashfile(q),"classes":sum(n.endswith(".class") for n in a),"entries":len(a),"rawChanged":raw,"normalized":normalized,"added":sorted(a.keys()-b.keys()),"removed":sorted(b.keys()-a.keys()),"changed":sorted(n for n in a.keys()&b.keys() if a[n]!=b[n])}
def main():
 p=argparse.ArgumentParser(description=__doc__)
 p.add_argument("--baseline-receipt",required=True,type=Path)
 p.add_argument("--core-checkout",required=True,type=Path)
 p.add_argument("--jade-inputs",required=True,type=Path)
 p.add_argument("--workers",type=int,default=2)
 p.add_argument("--resume",action="store_true")
 p.add_argument("--only-six",action="store_true")
 p.add_argument("--only-derived",action="store_true")
 args=p.parse_args()
 receipt=args.baseline_receipt.resolve(strict=True);assert hashfile(receipt)==BASELINE_SHA
 baseline=json.loads(receipt.read_text("utf8"))["targets"]
 core=args.core_checkout.resolve(strict=True)
 summary=core/"multiversion/validation-summary.json";assert hashfile(summary)==CORE_SUMMARY_SHA
 core_matrix=json.loads(summary.read_text("utf8"))["targets"]
 jade=json.loads(args.jade_inputs.read_text("utf8"))
 _,targets,_,_=routing();assert set(targets)==set(baseline)==set(core_matrix)==set(jade)
 qa=ROOT/"build/qa/market-guard-shared";qa.mkdir(parents=True,exist_ok=True)
 source_check=json.loads((qa/"official-export-24.json").read_text("utf8"));assert set(source_check)==set(targets)
 state_path=qa/"native-24-matrix.json"
 state=json.loads(state_path.read_text("utf8")) if args.resume and state_path.exists() else {"schema":1,"baselineReceipt":BASELINE_SHA,"coreSummary":CORE_SUMMARY_SHA,"sourceScope":"Two authoritative market/NBT sources; ordinary clean/check/build native wrappers","targets":{}}
 lock=threading.Lock()
 def persist(node,**v):
  with lock:
    row=state["targets"].setdefault(node,{})
    if v.get("stage")=="passed" and "error" in row:row["previousError"]=row.pop("error")
    row.update(v)
    state["updated"]=time.strftime("%Y-%m-%d %H:%M:%S")
    tmp=state_path.with_suffix(".new");tmp.write_text(json.dumps(state,indent=2)+"\n","utf8");tmp.replace(state_path)
    print(node,v.get("stage","update"),flush=True)
 def job(node):
  root=ROOT/"platforms"/node
  old=Path(baseline[node]["QShop-SellBox"]["file"]).resolve(strict=True)
  expected=baseline[node]["QShop-SellBox"]["sha256"];assert hashfile(old)==expected
  paired=unique(core/"platforms"/node,"2.4.3");core_hash=hashfile(paired);assert core_hash==core_matrix[node]["candidateSHA256"] and core_matrix[node]["contentParity"]
  j=Path(jade[node]["path"]).resolve(strict=True);assert "_qa" not in str(j).lower() and hashfile(j,"sha512")==jade[node]["sha512"]
  if node=="neoforge-1.21.1":assert hashfile(root/"libs/jade-neoforge-1.21.1.jar","sha512")==jade[node]["sha512"]
  previous=state["targets"].get(node,{})
  if args.resume and previous.get("stage")=="passed":
    artifact=unique(root,"2.2.1")
    if hashfile(artifact)==previous["jar"]["wholeSHA256"] and hashfile(Path(previous["log"]))==previous["logSHA256"]:
      print(node,"previous verified pass",flush=True);return
  try:
    if shutil.disk_usage(ROOT).free<40*(1<<30):raise RuntimeError("Disk safety pause")
    mc=node.split("-",1)[1];jdk=17 if mc=="1.20.1" else 21 if mc.startswith("1.") else 25
    home=os.environ.get(f"JAVA{jdk}_HOME");assert home and (Path(home)/"bin/java.exe").is_file()
    env={**os.environ,"JAVA_HOME":home,"PATH":str(Path(home)/"bin")+os.pathsep+os.environ["PATH"]}
    log=qa/f"{node}-native-build.log"
    persist(node,stage="running",java=jdk,profile=targets[node],log=str(log),coreSHA256=core_hash,jadeSHA512=jade[node]["sha512"])
    cmd=[str(root/"gradlew.bat"),"--offline","--no-daemon","--max-workers=2","--console=plain",f"-Pqshop_jar={paired}",f"-Pqshop_sha256={core_hash}","-Pqshop_version=2.4.3",f"-Pjade_jar={j}","clean","check","build"]
    with log.open("wb") as f:rc=subprocess.run(cmd,cwd=root,env=env,stdout=f,stderr=subprocess.STDOUT,creationflags=getattr(subprocess,"CREATE_NO_WINDOW",0),timeout=1800).returncode
    text=log.read_text("utf8",errors="replace")
    if rc or "BUILD SUCCESSFUL" not in text:raise RuntimeError(f"Gradle {rc}: {log}")
    assert "SELLBOX_MARKET_FENCE_PASS checks=16" in text,log
    if node=="fabric-1.21.1":assert "FabricSellBoxChecks: 74 checks passed" in text and "SellBox business notice envelope: PASS" in text,log
    evidence={}
    legacy=bool(re.fullmatch(r"(?:fabric|neoforge)-1\.21\.(?:4|5|8|10|11)",node))
    for rel in RELS:
      projected=root/"build/generated/sources/sellboxMarket"/rel;h=hashfile(projected)
      assert h==source_check[node]["files"][rel]["sourceSHA256"],(node,rel)
      name=Path(rel).name
      assert f"SELLBOX_STONECUTTER_MARKET target={node} profile={targets[node]} file={name} sha256={h}" in text
      selected=root/"build/generated/sources/sellbox121/main"/rel if legacy else projected
      final=hashfile(selected)
      assert f"SELLBOX_STONECUTTER_MARKET_NATIVE target={node} file={name} sha256={final}" in text
      evidence[rel]={"projectedSHA256":h,"nativeSHA256":final}
    jar=unique(root,"2.2.1");verdict=compare(jar,old,node)
    verdict["contentParity"]=not any(verdict[k] for k in ("added","removed","changed"));verdict["wholeParity"]=verdict["wholeSHA256"]==expected
    persist(node,stage="passed" if verdict["contentParity"] else "parity failure",sources=evidence,jar=verdict,candidate=str(jar),guardChecks=16,logSHA256=hashfile(log))
  except Exception as exc:persist(node,stage="blocked",error=repr(exc))
 assert not (args.only_six and args.only_derived)
 nodes=FIRST if args.only_six else [n for n in targets if n not in FIRST] if args.only_derived else FIRST+[n for n in targets if n not in FIRST]
 with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as pool:list(pool.map(job,nodes))
 passed=sum(x.get("stage")=="passed" for x in state["targets"].values());print(f"Passed {passed}/24 (requested {len(nodes)} targets)",flush=True)
 if not all(state["targets"].get(n,{}).get("stage")=="passed" for n in nodes):raise SystemExit(1)
if __name__=="__main__":main()
