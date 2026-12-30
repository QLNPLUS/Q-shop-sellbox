#!/usr/bin/env python3
"""CPU fixture using actual UI Lib geometry + actual QShop native-slot binder source.

Supply path to UiContainerWorkspace.java and ShopNativeSlots.java from the matching
experimental worktrees. No installed game data, network, or user inventory is read.
"""
import subprocess, sys, tempfile, shutil
from pathlib import Path

def main():
    if len(sys.argv)!=3: raise SystemExit("Usage: test_workspace.py <UiContainerWorkspace.java> <ShopNativeSlots.java>")
    geometry,binder=[Path(a).resolve() for a in sys.argv[1:]]
    base=Path(__file__).resolve().parents[1]
    src=base/"src/sightplaneClient/java/com/qshop/sellbox/client"
    test=base/"src/sightplaneTest/java/com/qshop/sellbox/client/SellBoxWorkspaceProof.java"
    javac,java=shutil.which("javac"),shutil.which("java")
    assert javac and java
    with tempfile.TemporaryDirectory(prefix="sellbox-workspace-proof-") as td:
        td=Path(td)
        stubs={
            "net/minecraft/world/inventory/Slot.java":"""
package net.minecraft.world.inventory;
public class Slot { public final int x,y; public Slot(int x,int y){this.x=x;this.y=y;} }
""",
            "net/minecraft/world/inventory/AbstractContainerMenu.java":"""
package net.minecraft.world.inventory;
public class AbstractContainerMenu {public final java.util.List<Slot> slots=new java.util.ArrayList<>();}
""",
            "com/mojang/logging/LogUtils.java":"""
package com.mojang.logging;
public class LogUtils {public static Logger getLogger(){return new Logger();}
public static class Logger {public void warn(String message,Throwable e){System.err.println(message);e.printStackTrace();}}}
"""}
        files=[]
        for rel,body in stubs.items():
            p=td/rel;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(body,encoding="utf8");files.append(str(p))
        out=td/"out";out.mkdir()
        header_sources=[geometry.parent/(name+".java") for name in ("UiSectionHeader","UiGeometry","UiScale","UiAnchor","UiResizeHandle","UiSpacing","UiTokens","UiMath","UiScrollModel")]
        subprocess.run([javac,"--release","17","-encoding","UTF-8","-d",str(out),*files,str(geometry),str(binder),*[str(p) for p in header_sources],
                        *[str(src/x) for x in ("SellBoxWorkspace.java","SellBoxWorkspaceMount.java","SellBoxSettingsLayout.java","SellBoxOwnerForm.java")],str(test)],check=True)
        subprocess.run([java,"-cp",str(out),"com.qshop.sellbox.client.SellBoxWorkspaceProof"],check=True)
if __name__=="__main__":main()
