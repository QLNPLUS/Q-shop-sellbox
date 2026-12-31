"""Actual disposable SellBox sale, market guard, notice and restart probe.

Only local verified artifacts and the stable Minecraft toolchains are loaded.
No CI, publishing, public server, production config edits or QA dependencies.
"""
import argparse,hashlib,json,os,socket,sys,time,uuid,zipfile
from pathlib import Path as P
from verify_projection import ROOT,HERE
from verify_native_matrix import unique,hashfile,CORE_SUMMARY_SHA
import nbtlib,re
NODES={"fabric-1.20.1":17,"fabric-1.21.1":21,"forge-1.20.1":17,"neoforge-1.21.1":21}
def props(p):return dict(l.strip().split("=",1) for l in p.read_text("utf8").splitlines() if "=" in l and not l.strip().startswith("#"))
BUBBLE_HASHES={"forge-1.20.1":"fe301bbce499d0be3754bd6ac48f058f382b6f5d9cca43e123dbf3e6a5dcee8e","neoforge-1.21.1":"5845fad799f67fefbfa5712574b448f0a9dbb521ffbfd4c4b9b2ebe87441515c","fabric-1.20.1":"d7b518c17b58294cd56c2f66c5c4bb2921a2dd5ba921d2feeee1066b07bac75f","fabric-1.21.1":"ce152537e80795a846914ff9d9d30d92146a85683636b11c8d3557c245cb3ca1"}
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument("node",choices=NODES)
parser.add_argument("mode",choices=("bubble","native"))
parser.add_argument("--toolchains",required=True,type=P,help="Canonical stable _toolchains/minecraft")
parser.add_argument("--bubble-root",type=P,help="Verified Bubble 1.8.0 source build checkout")
parser.add_argument("--observer",required=True,type=P,help="Freshly built or verified shared QA-only QShop observer (not a production dependency)")
parser.add_argument("--core-checkout",required=True,type=P,help="Current verified QShop 2.4.3 checkout")
parser.add_argument("--restart",action="store_true",help="Also verify real cold restart, retained marker and explicit reconciliation")
args=parser.parse_args()
t=args.node;n=args.toolchains.resolve(strict=True);assert "_qa" not in str(n).lower()
sys.path[:0]=[str(n),str(n/"forge-1.20.1-47.4.20")]
import private_display as pd
g=P.home()/".gradle/caches/modules-2/files-2.1"
mc=t.split("-",1)[1];kind=t.split("-",1)[0]
native=ROOT/"platforms"/t
config=props(native/"gradle.properties")
if kind=="fabric":
    import fabric_runtime as rt
    loader=config["loader_version"];api=config["fabric_api_version"]
    def coord(v):
        group,name,version=v.split(":")
        files=list((g/group/name/version).glob("*/"+name+"-"+version+".jar"))
        assert len(files)==1,(v,files)
        p=files[0];assert int(p.parent.name,16)==int(hashlib.sha1(p.read_bytes()).hexdigest(),16),p
        return p
    original=rt.profile
    def profile(node):
        d,jdk,pr=original(node);pr["fabricApi"]=str(coord("net.fabricmc.fabric-api:fabric-api:"+api))
        ld=coord("net.fabricmc:fabric-loader:"+loader)
        with zipfile.ZipFile(ld) as z:installer=json.loads(z.read("fabric-installer.json"))
        for side in ("server","client"):
            deps=installer["libraries"]["common"]+installer["libraries"].get(side,[])
            required=[]
            for dep in deps:
                x=coord(dep["name"])
                assert not dep.get("sha256") or rt.sha(x)==dep["sha256"],x
                required.append(str(x))
            old=pr[side]["cp"];meta=[k for k in old if "/libraries/net/fabricmc/intermediary/" in P(k).as_posix()]
            assert len(meta)==1
            index=next(i for i,v in enumerate(old) if P(v).name.startswith("fabric-loader-"))
            pr[side]["cp"]=[*required,*meta,str(ld)]+old[index+1:]
        return d,jdk,pr
    rt.profile=profile
elif kind=="forge":
    os.environ["MC_FORGE_1201_TOOLCHAIN"]=str(n/"forge-1.20.1-47.4.20")
    import forge_runtime as rt
    loader="47.4.20";api=None
else:
    import forge_runtime as rt
    loader=config.get("neo_version","21.1.248");api=None
    assert loader=="21.1.248"
    tool=n/"neoforge-1.21.1-21.1.248"
    rt.BASE=tool
    def verify_target(target):
        assert target=="neoforge-1.21.1"
    rt.verify_target=verify_target
    def neo_args(target,side,d,port):
        verify_target(target);assert d.resolve().is_relative_to(ROOT.resolve())
        profile=json.loads((tool/("run"+side.title()+".json")).read_text("utf8"))
        cp=[P(x) for x in profile["raw"].split(";") if x.endswith(".jar")]
        assert cp and all(x.is_file() and "_qa" not in str(x).lower() for x in cp)
        rt.write(d/"cp.txt",'-cp\n"'+";".join(x.as_posix() for x in cp)+'"\n')
        vm=tool/(side+"RunVmArgs.txt");prog=tool/(side+"RunProgramArgs.txt")
        assert vm.is_file() and prog.is_file() and "_qa" not in (vm.read_text("utf8")+prog.read_text("utf8")).lower()
        java=P(os.environ.get("MC_JAVA21_HOME",r"C:\Program Files\Java\jdk-21"))/"bin/java.exe"
        out=[str(java),"-Xmx"+("2500m" if side=="client" else "1600m"),"-Xms256m","-XX:ActiveProcessorCount=2","-Djdk.net.unixdomain.tmpdir="+os.environ.get("MC_UNIX_SOCKET_TEMP", str(n.parent.parent/"temp")).replace("\\","/"),"-Dfile.encoding=UTF-8","-Duser.language=en","-Duser.country=US","-Djava.net.preferIPv4Stack=true","-Dterminal.jline=false","-Dterminal.ansi=false","@"+str(vm),"@cp.txt","net.neoforged.devlaunch.Main","@"+str(prog)]
        if side=="server":return out+["nogui"]
        return out+["--username","Cedar","--uuid","bc80b3559666387c923abdc8a63c0cef","--accessToken","0","--userType","legacy","--width","2560","--height","1440","--quickPlayMultiplayer","127.0.0.1:"+str(port)]
    rt.args=neo_args

state=json.loads((ROOT/"build/qa/market-guard-shared/native-24-matrix.json").read_text("utf8"))["targets"][t]
addon=unique(native,"2.2.1")
assert state["stage"]=="passed" and state["jar"]["contentParity"] and rt.sha(addon)==state["jar"]["wholeSHA256"]
core_root=args.core_checkout.resolve(strict=True)
summary=core_root/"multiversion/validation-summary.json"
assert hashfile(summary)==CORE_SUMMARY_SHA
core_proof=json.loads(summary.read_text("utf8"))
core=unique(core_root/"platforms"/t,"2.4.3")
assert rt.sha(core)==state["coreSHA256"]==core_proof["targets"][t]["candidateSHA256"]
# Probe is a test-only tool from the tracked QShop verifier. It is not compiled or bundled with SellBox.
probe_hash=rt.sha(args.observer)
assert any(x["node"]==t and x["observerSHA256"]==probe_hash for x in core_proof["runtimeScenarios"]),probe_hash
mods=[core,addon]
if args.mode=="bubble":
    assert args.bubble_root
    bubble=args.bubble_root/t/"build/libs/bubble_anyway-1.8.0.jar"
    assert rt.sha(bubble)==BUBBLE_HASHES[t],bubble
    mods.append(bubble)
root=ROOT/"build/qa/market-guard-shared/runtime-runs"/(t+"-"+args.mode+"-"+uuid.uuid4().hex[:8])
root.mkdir(parents=True,exist_ok=False)
print(root,flush=True)
if kind=="forge":
    old_write=rt.write
    def forge_test_write(path,data):
        if P(path).name=="server.properties" and P(path).resolve().is_relative_to(root.resolve()):
            data += "\nnetwork-compression-threshold=-1\nbroadcast-console-to-ops=false\n"
        return old_write(path,data)
    rt.write=forge_test_write
market={"marketId":"qa:iron","referenceItems":8,"dropPercent":5,"recoveryPercent":0,"randomAmplitudePercent":0}
rule="minecraft:iron_ingot|100|coins|qa:iron"
config_value={"defaultCurrency":"coins","sellSound":False,"blockSellSound":False,"markets":[market],"marketRules":[rule]}
orig=rt.setup
def setup(node,d,side):
    orig(node,d,side)
    for m in mods:rt.clone(m,d/"mods")
    if side=="server":
        if kind=="fabric":rt.write(d/"config/qshop_sellbox.json",json.dumps(config_value))
        else:
            f="defaultCurrency=\"coins\"\nsellSound=false\nblockSellSound=false\nmarkets=['"+json.dumps(market,separators=(",",":"))+"']\nmarketRules=[\""+rule+"\"]\n"
            rt.write(d/"config/qshop_sellbox-common.toml",f)
    else:
        rt.clone(args.observer,d/"mods")
        if args.mode=="bubble":
            rt.write(d/"config/bubble_anyway/client.toml","notices.enabled = true\ntoast.enabled = false\n" if kind=="fabric" else "[notices]\nenabled=true\n[toast]\nenabled=false\n[toast.advancement]\nenabled=false\n[toast.recipe]\nenabled=false\n")
        if kind!="fabric":rt.write(d/"config/forge-client.toml","[client]\nshowLoadWarnings = false\n")
        rt.write(d/"options.txt","lang:en_us\npauseOnLostFocus:false\nskipMultiplayerWarning:true\njoinedFirstServer:true\nonboardAccessibility:false\nrenderDistance:3\nsimulationDistance:5\nmaxFps:40\nenableVsync:false\nfullscreen:false\nguiScale:3\nsoundCategory_master:0.0\ntutorialStep:none\nnarrator:0\n")
rt.setup=setup
with socket.socket() as so:so.bind(("127.0.0.1",0));port=so.getsockname()[1]
server=root/"server";world=server/"local";data=world/"data"
marker=data/"qshop_sellbox_guard"/(str(uuid.UUID(bytes=hashlib.md5(b"qa:iron").digest(),version=3))+".dirty")
saved=data/"qshop_sellbox_markets.dat"
receipt={"node":t,"loader":kind+" "+loader,"mode":args.mode,"hashes":{m.name:rt.sha(m) for m in mods},"probeSHA256":probe_hash,"market":market,"trades":[],"restart":{}}
def save():rt.write(root/"receipt.json",json.dumps(receipt,indent=2))
save()
def run(ns,actions):
    p=root/("client"+str(ns))
    with rt.server(t,server,port,num=ns) as (cmd,log):
        print("server ready",ns,flush=True);setup(t,p,"client");a=rt.args(t,"client",p,port);a[a.index("--width")+1]="2560";a[a.index("--height")+1]="1440"
        with pd.Private() as ds:
            ds.proof(p);ds.spawn(a,p);rt.wait(lambda:"Cedar joined" in log(),150);print("client joined",ns,flush=True)
            def request(op,**kw):
                nonce=uuid.uuid4().hex;temp=p/"pilot-request.new";reply=p/"pilot-reply.json"
                # Drop the acknowledged reply before sending the next request. Otherwise
                # polling an old file can deny the observer's atomic replacement on Windows.
                # Never retry a command: one nonce corresponds to exactly one action.
                def clear_reply():
                    try: reply.unlink(missing_ok=True); return True
                    except PermissionError: return False
                rt.wait(clear_reply,5)
                temp.write_text(json.dumps({"id":nonce,"op":op,**kw}),"utf8")
                def publish():
                    try:os.replace(temp,p/"pilot-request.json");return True
                    except PermissionError:return False
                rt.wait(publish,5)
                def done():
                    try:
                        z=json.loads(reply.read_text("utf8"))
                        if z.get("id")==nonce:return z
                    except (OSError,ValueError):return False
                z=rt.wait(done,20)
                if "error" in z:raise AssertionError(z)
                return z["state"]
            def inspect():return request("inspect")
            initial=inspect();assert initial["bubblePresent"]==(args.mode=="bubble")
            assert [initial["frameWidth"],initial["frameHeight"]]==[2560,1440]
            def amount_text(n):return str(n)
            def norm(v):return v.replace(",","").replace(" ","").lower()
            def wallet(expected):
                def matching(v):
                    return [x for x in v["chat"] if re.fullmatch(r"-coins:"+str(expected)+r"(?:\.0+)?",norm(x))]
                prior=len(matching(inspect()))
                request("playercmd",command="qshop balance")
                def found():
                    observed=matching(inspect())
                    return observed if len(observed)>prior else False
                return rt.wait(found,20)
            def inventory(count):
                result=cmd("data get block 2 101 0 inventory")
                if count==0:assert "minecraft:iron_ingot" not in result and "Items" in result,result
                else:assert "minecraft:iron_ingot" in result and (f"Count: {count}b" in result or f"count: {count}" in result),result
                return result
            def load_items(count):
                item_count=f"Count:{count}b" if mc=="1.20.1" else f"count:{count}"
                cmd('data merge block 2 101 0 {sellMode:0,saleIntervalTicks:1200,nextSaleTick:999999999L,showActionBarNotification:1b,showChatNotification:1b,inventory:{Size:27,Items:[{Slot:0b,id:"minecraft:iron_ingot",'+item_count+'}]}}')
            def fire():
                cmd('data merge block 2 101 0 {nextSaleTick:0L}')
            def notice(units,amount):
                target=norm(f"Sell box sold {units} items for {amount} Coins")
                def found():
                    v=inspect()
                    native=[x for x in v["chat"] if target in norm(x)]
                    marked=[x for x in v["bubbles"] if "/qshop_sellbox/" in x["id"] and target in norm(x["text"])]
                    if args.mode=="bubble":return (v,marked) if marked and not native else False
                    return (v,native) if native and not v["bubbles"] else False
                state,values=rt.wait(found,25)
                assert len(values)==1,values
                return values
            def purchase(units,gain,balance,left):
                fire();observed=notice(units,gain)
                w=wallet(balance);i=inventory(left)
                assert marker.is_file() and marker.read_text("utf8")=="qa:iron\n"
                receipt["trades"].append({"session":ns,"itemsSold":units,"proceeds":gain,"wallet":balance,"walletReadback":w,"remainingItems":left,"inventoryReadback":i,"notice":observed,"markerSHA256":rt.sha(marker)})
                save();print("sale",ns,units,gain,balance,left,flush=True)
            actions(cmd,log,inspect,wallet,inventory,load_items,fire,purchase)
def first(cmd,log,inspect,wallet,inventory,load_items,fire,purchase):
    for c in ["gamerule doMobSpawning false","fill -3 100 -3 4 100 4 minecraft:stone","tp Cedar 0.5 101 0.5","qshop currency set Cedar coins 0","setblock 2 101 0 qshop_sellbox:sell_box","data modify block 2 101 0 owner set from entity Cedar UUID"]:
        cmd(c)
    wallet(0);load_items(11)
    purchase(8,800,800,3)
    purchase(3,285,1085,0)
    cmd("save-all flush")
run(1,first)
def persisted(total,progress):
    assert saved.is_file() and not marker.exists(),(saved,marker)
    s=nbtlib.load(saved)["data"];m=s["markets"]["qa:iron"]
    row={k:int(m[k]) for k in ("total","progress","trend","anchor")}
    assert row["total"]==total and row["progress"]==progress and row["trend"]==9500,row
    return {"market":row,"salt":int(s["salt"]),"savedSHA256":rt.sha(saved),"guardRemovedAfterCleanStop":True}
receipt["cleanStop1"]=persisted(11,3);save()
if args.restart:
    # Explicit synthetic interrupted-session marker only in this freshly created QA world.
    # No wallet/inventory mutation is used to simulate the crash.
    marker.parent.mkdir(parents=True,exist_ok=True);marker.write_text("qa:iron\n","utf8")
    receipt["restart"]["simulatedInterruptedMarkerSHA256"]=rt.sha(marker);save()
    def second(cmd,log,inspect,wallet,inventory,load_items,fire,purchase):
        receipt["restart"]["walletAfterColdStart"]=wallet(1085)
        receipt["restart"]["inventoryAfterColdStart"]=inventory(0);load_items(1)
        fire()
        rt.wait(lambda:"paused after an interrupted session" in log(),25)
        time.sleep(.6)
        receipt["restart"]["blockedWallet"]=wallet(1085)
        receipt["restart"]["blockedInventory"]=inventory(1)
        assert marker.is_file()
        visible=inspect()
        assert not any("/qshop_sellbox/" in x["id"] for x in visible["bubbles"])
        assert not any("sell box sold" in x.lower() for x in visible["chat"])
        cmd("sellbox market qa:iron acknowledge")
        rt.wait(lambda:not marker.exists(),15)
        receipt["restart"]["ackWalletUnchanged"]=wallet(1085);receipt["restart"]["ackInventoryUnchanged"]=inventory(1)
        save()
        purchase(1,95,1180,0)
        cmd("save-all flush")
    run(2,second)
    receipt["cleanStop2"]=persisted(12,4)
    assert receipt["cleanStop1"]["salt"]==receipt["cleanStop2"]["salt"]
receipt["passed"]=True;save()
print("PASS",t,args.mode,"restart",args.restart,flush=True)
