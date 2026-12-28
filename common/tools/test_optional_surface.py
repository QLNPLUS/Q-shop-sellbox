#!/usr/bin/env python3
"""Run with JDK 17+ on PATH. Fixtures assert ABI fallback/real-slot frame coordinates, not Minecraft QA."""
import os, shutil, subprocess, tempfile
from pathlib import Path

def run(*args):
    return subprocess.run([str(v) for v in args], check=True)

def main():
    base=Path(__file__).resolve().parents[1]
    src=base/"src/sightplaneClient/java/com/qshop/sellbox/client"
    test=base/"src/sightplaneTest/java/com/qshop/sellbox/client/SellBoxOwnerFormTest.java"
    javac,java=shutil.which("javac"),shutil.which("java")
    if not javac or not java: raise RuntimeError("JDK 17 or later must be on PATH")
    with tempfile.TemporaryDirectory(prefix="sellbox-shim-") as tmp:
        tmp=Path(tmp)
        def write(rel,body):
            dest=tmp/rel; dest.parent.mkdir(exist_ok=True,parents=True)
            dest.write_text(body,encoding="utf-8"); return dest
        fixtures={
        "net/minecraft/client/gui/GuiGraphics.java": "package net.minecraft.client.gui; public final class GuiGraphics {}",
        "net/minecraft/network/chat/Component.java": "package net.minecraft.network.chat; public final class Component { public static Component translatable(String k){return new Component();} }",
        "net/minecraft/world/inventory/Slot.java": """package net.minecraft.world.inventory;
public class Slot {public int x,y; public boolean active; public Slot(int x,int y){this.x=x;this.y=y;active=true;}
public boolean isActive(){return active;}}""",
        "net/minecraft/world/inventory/AbstractContainerMenu.java":"""package net.minecraft.world.inventory;
public class AbstractContainerMenu { public java.util.ArrayList<Slot> slots=new java.util.ArrayList<>();}""",
        "com/mojang/logging/LogUtils.java":"""package com.mojang.logging; public final class LogUtils {
public static Logger getLogger(){return new Logger();} public static class Logger {public void warn(String msg,Throwable t) {}}}""",
        "Main.java":"""import com.qshop.sellbox.client.SellBoxSurface;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.*;
public class Main {
 public static void check(boolean test){if(!test) throw new AssertionError();}
 @SuppressWarnings("unchecked") public static void main(String[] args) throws Exception {
   var menu=new AbstractContainerMenu(); int ox=61,oy=9;
   for(int i=0;i<63;i++) menu.slots.add(new Slot(8+i%9*18,i<27?18+i/9*18:i<54?84+(i-27)/9*18:142));
   var stackRef=menu.slots.get(6);
   GuiGraphics g=new GuiGraphics();
   check(SellBoxSurface.layout(960,540,false,20,20,9)==null); // UI1/unsupported host never mounts UI2
   if(args[0].equals("on")){
     var api=Class.forName("com.qshop.client.presentation.ShopUi");
     check(SellBoxSurface.enabled()); check(SellBoxSurface.metric("peerGap",30)==7);
     check(SellBoxSurface.color("text",22)==23);
     check(SellBoxSurface.text(g,new Component(),0,0,16,16,"body",false,0xff101010));
     var draws=(java.util.List<String>)api.getField("draws").get(null);
     check(SellBoxSurface.inventory(g,menu,ox,oy,176,166));
     check(draws.size()==64 && draws.get(0).equals("panel:61:9:176:166:0"));
     for(int i=0;i<63;i++){
       Slot s=menu.slots.get(i);
       check(draws.get(i+1).equals("slot:"+(ox+s.x-1)+":"+(oy+s.y-1)+":18:18:0"));
     }
     check(menu.slots.get(6)==stackRef); draws.clear();
     stackRef.active=false; SellBoxSurface.inventory(g,menu,ox,oy,176,166); check(draws.size()==63);
     api.getField("on").setBoolean(null,false); check(!SellBoxSurface.enabled());
     draws.clear(); check(!SellBoxSurface.inventory(g,menu,ox,oy,176,166) && draws.isEmpty());
     api.getField("on").setBoolean(null,true); check(SellBoxSurface.enabled()); SellBoxSurface.closeScreen();
     check(api.getField("closed").getInt(null)==1);
   } else {
     check(!SellBoxSurface.enabled()); check(!SellBoxSurface.inventory(g,menu,ox,oy,176,166));
     check(!SellBoxSurface.text(g,new Component(),0,0,16,16,"body",false,0xff101010));
     check(SellBoxSurface.metric("peerGap",30)==30 && SellBoxSurface.color("text",22)==22);
     SellBoxSurface.closeScreen();
   }
   System.out.println("PASS: optional surface "+args[0]);
 }
}"""}
        files=[write("stubs/"+k,v) for k,v in fixtures.items()]
        classes=tmp/"classes";classes.mkdir()
        run(javac,"--release","17","-encoding","UTF-8","-d",classes,*files,src/"SellBoxSurface.java",src/"SellBoxOwnerForm.java",src/"SellBoxWorkspace.java",src/"SellBoxSettingsLayout.java",test)
        run(java,"-cp",classes,"com.qshop.sellbox.client.SellBoxOwnerFormTest")
        run(java,"-cp",classes,"Main","absent")
        for kind in ["incompatible","on"]:
            api=write(kind+"/src/com/qshop/client/presentation/ShopUi.java", """package com.qshop.client.presentation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
public class ShopUi {
 public static boolean on=true; public static int closed;
 public static java.util.List<String> draws=new java.util.ArrayList<>();
 public static boolean enabled(){return on;}
 public static void closeScreen(){closed++;}
 public static boolean draw(GuiGraphics g,String r,int x,int y,int w,int h,int s){
  if(on)draws.add(r+":"+x+":"+y+":"+w+":"+h+":"+s); return on;
 }
 public static boolean text(GuiGraphics g,Component c,int x,int y,int w,int h,String r,boolean ctr,int col){return on;}
 public static int color(String r,int c){return on?c+1:c;}
 """+("public static int metric(String r,int c){return on?7:c;}" if kind=="on" else "")+"}")
            out=tmp/kind/"classes";out.mkdir()
            run(javac,"--release","17","-cp",classes,"-d",out,api)
            run(java,"-cp",str(out)+os.pathsep+str(classes),"Main",kind)
if __name__=="__main__": main()
