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
        "net/minecraft/client/gui/Font.java": "package net.minecraft.client.gui; public final class Font {}",
        "net/minecraft/client/gui/components/EditBox.java": "package net.minecraft.client.gui.components; public class EditBox {}",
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
   if(args[0].equals("old-glass")){
     check(SellBoxSurface.enabled());check(SellBoxSurface.layout(960,540,false,20,20,9)==null);
     System.out.println("PASS: previous glass ABI uses original UI without panelHeader.");return;
   }
   if(args[0].equals("glass")){
     var api=Class.forName("com.qshop.client.presentation.ShopUi");
     var w=SellBoxSurface.layout(960,540,false,20,20,9);
     check(w!=null);
     check(SellBoxSurface.glass(g,960,540,w,false));
     int[] panes=(int[])api.getField("glass").get(null);
     var hdr=w.header();var sale=w.salePane();var player=w.playerPane();
     check(java.util.Arrays.equals(panes,new int[]{hdr.x(),hdr.y(),hdr.w(),hdr.h(),sale.x(),sale.y(),sale.w(),sale.h(),player.x(),player.y(),player.w(),player.h()}));
     check(SellBoxSurface.glass(g,960,540,w,true));
     panes=(int[])api.getField("glass").get(null);var a=w.settings().panel(0);var b=w.settings().panel(1);
     check(java.util.Arrays.equals(panes,new int[]{hdr.x(),hdr.y(),hdr.w(),hdr.h(),a.x(),a.y(),a.w(),a.h(),b.x(),b.y(),b.w(),b.h()}));
     var command=SellBoxSurface.layout(960,540,true,0,0,9);check(command!=null&&command.settings()==null);
     check(SellBoxSurface.glass(g,960,540,command,false));
     SellBoxSurface.workspaceInventory(g,menu,w,false);SellBoxSurface.header(g,w,new Component());
     var draws=(java.util.List<String>)api.getField("draws").get(null);
     check(draws.size()==63&&draws.stream().allMatch(d->d.startsWith("slot:")));
     int[] head=(int[])api.getField("lastHeader").get(null);
     check(java.util.Arrays.equals(head,new int[]{w.title().x(),w.title().y(),w.title().w(),w.title().h(),8}));
     check(SellBoxSurface.inputField(new net.minecraft.client.gui.Font(),w.settings().rect(com.qshop.sellbox.client.SellBoxSettingsLayout.Field.INPUT,new int[2]),new Component())!=null);
     api.getField("on").setBoolean(null,false);
     check(!SellBoxSurface.glass(g,960,540,w,false)&&SellBoxSurface.layout(960,540,false,20,20,9)==null);
     SellBoxSurface.closeScreen();check(api.getField("closed").getInt(null)==1);
     System.out.println("PASS: shared glass tuples, native field ABI, no duplicate per-panel fill and toggle fallback.");return;
   }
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
        for kind in ["incompatible","on","old-glass","glass"]:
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
 """+("public static int metric(String r,int c){return on?7:c;}" if kind!="incompatible" else "")+("""
 public static int[] glass;
 public static int[] workspace(int w,int h,int count,int cols,int rows,int pitch,int titleH,int caption,int pad,int gutter,int gap,int outer){
  int pw=9*pitch+2*pad,ah=caption+2*pad+3*pitch,bh=caption+2*pad+4*pitch+gap;
  int rw=2*pw+gutter,rh=titleH+gap+bh,x=(w-rw)/2,y=(h-rh)/2,py=y+titleH+gap,bx=x+pw+gutter;
  return on?new int[]{0,x,y,rw,rh,x,y,rw,titleH,x,py,pw,ah,bx,py,pw,bh,x+pad+1,py+pad+caption+1,pw+gap,bx+pad+1,py+pad+caption+1,bx+pad+1,py+pad+caption+1+3*pitch+gap}:null;
 }
 public static boolean panelGlass(GuiGraphics g,int w,int h,int[] r){glass=r.clone();return on;}
 public static int[] lastHeader;
 public static boolean panelHeader(GuiGraphics g,Component c,int x,int y,int w,int h,double scale,int[] trailing){lastHeader=new int[]{x,y,w,h,trailing.length};return on;}
 public static net.minecraft.client.gui.components.EditBox inputField(net.minecraft.client.gui.Font font,int x,int y,int w,int h,Component c,int cap){return on?new net.minecraft.client.gui.components.EditBox():null;}
 """ if kind in ("glass","old-glass") else "")+"}")
            if kind=="old-glass":
                api.write_text(api.read_text(encoding="utf8").replace("panelHeader(","sectionHeader("),encoding="utf8")
            out=tmp/kind/"classes";out.mkdir()
            run(javac,"--release","17","-cp",classes,"-d",out,api)
            run(java,"-cp",str(out)+os.pathsep+str(classes),"Main",kind)
if __name__=="__main__": main()
