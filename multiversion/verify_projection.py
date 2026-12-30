"""Verify Stonecutter market/NBT exports against the exact historical source flavor."""
import argparse, hashlib, json, re, subprocess
from pathlib import Path
HERE=Path(__file__).resolve().parent
ROOT=HERE.parent
BASE="fc58a9988feda104b9c4385673374fe18df8c885"
RELS={"com/qshop/sellbox/MarketFence.java":4,"com/qshop/sellbox/NbtStrings.java":3}
OPEN=re.compile(r"^([ \t]*)//\? if ([a-z]+) \{$")
END=re.compile(r"^([ \t]*)(\*/)?//\?\}(?: else(?: if ([a-z]+))? (\{))?$")
OLD_DOC="/** Converts the JSON-shaped NBT accepted by KubeJS/config into Minecraft tags. */"
SHARED_DOC="/** Converts the JSON-shaped NBT accepted by configuration into Minecraft tags. */"
def routing():
 p=dict(line.split("=",1) for line in (HERE/"market-routing.properties").read_text("utf8").splitlines() if line and not line.startswith("#"))
 flags=set(p["flags"].split(","))
 targets={k[7:]:v for k,v in p.items() if k.startswith("target.")}
 profiles={k[8:]:set(filter(None,v.split(","))) for k,v in p.items() if k.startswith("profile.")}
 origins={k[7:]:v for k,v in p.items() if k.startswith("origin.")}
 assert len(targets)==24 and len(profiles)==4 and set(targets.values())==profiles.keys()==origins.keys()
 assert all(x<=flags for x in profiles.values())
 return flags,targets,profiles,origins
def normalize_export(text,flags,enabled,blocks):
 text=text.replace("\r\n","\n");assert text.endswith("\n")
 out=[];indent=None;body=[];count=0;picked=False;else_seen=False
 for line in text[:-1].split("\n"):
    if indent is None:
      m=OPEN.fullmatch(line)
      if m:
        indent,flag=m.groups();assert flag in flags
        selected=flag in enabled;count+=1;picked=selected;else_seen=False;body=[]
      else:
        assert "//?" not in line,line
        out.append(line)
      continue
    m=END.fullmatch(line)
    if not m:
      assert "//?" not in line and "*/" not in line,line
      body.append(line);continue
    space,comment,flag,next_arm=m.groups()
    assert space==indent and body
    inactive=body[0].startswith(indent+"/*")
    assert inactive==bool(comment) and inactive!=selected,(line,body[0])
    if not inactive:out.extend(body)
    body=[]
    if next_arm:
      assert not else_seen and (flag is None or flag in flags)
      selected=not picked and (flag is None or flag in enabled)
      picked|=selected;else_seen=flag is None
    else:indent=None
 assert indent is None and count==blocks
 return "\n".join(out)+"\n"
def original(profile,rel):
 _,_,_,origins=routing()
 return subprocess.check_output(["git","-C",str(ROOT),"show",BASE+":"+origins[profile]+rel]).decode("utf8").replace("\r\n","\n")
def verify(nodes):
 flags,targets,profiles,_=routing();result={}
 for node in nodes:
    profile=targets[node];root=HERE/"versions"/node/"build/sellbox-market-export"
    assert {p.relative_to(root).as_posix() for p in root.rglob("*.java")}==RELS.keys()
    result[node]={"profile":profile,"files":{}}
    for rel,count in RELS.items():
      projected=normalize_export((root/rel).read_text("utf8"),flags,profiles[profile],count)
      expected=original(profile,rel);doc_only=False
      if profile=="shared26" and rel.endswith("NbtStrings.java"):
        # Exactly one non-code historical Javadoc spelling is normalized; native source
        # generation restores it, and native class/JAR comparison checks full bytecode.
        assert projected.count(OLD_DOC)==1 and expected.count(SHARED_DOC)==1
        projected=projected.replace(OLD_DOC,SHARED_DOC)
        doc_only=True
      if projected!=expected:
        import difflib
        raise AssertionError("\n".join(difflib.unified_diff(expected.splitlines(),projected.splitlines(),fromfile=profile,tofile=node,n=2)))
      result[node]["files"][rel]={"lines":len(projected.splitlines()),"sourceSHA256":hashlib.sha256(projected.encode()).hexdigest(),"officialDocNormalization":doc_only}
 return result
if __name__=="__main__":
 parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("--smoke",action="store_true")
 args=parser.parse_args();_,targets,_,_=routing()
 result=verify(["fabric-1.20.1","fabric-1.21.1","neoforge-26.1.2","fabric-26.1.2"] if args.smoke else list(targets))
 output=ROOT/"build/qa/market-guard-shared";output.mkdir(parents=True,exist_ok=True)
 (output/("official-export-smoke.json" if args.smoke else "official-export-24.json")).write_text(json.dumps(result,indent=2)+"\n","utf8")
 print("Verified official exports:",len(result),"targets /",sum(len(x["files"]) for x in result.values()),"files")
