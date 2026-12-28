package com.qshop.sellbox.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Client-only consumer of QShop's optional ShopUi contract. There is no binary linkage to
 * QShop's experimental API or Sightplane; legacy QShop can still run this addon unchanged.
 * One lookup per classloader (never per slot or per frame). Availability/opt-out is queried
 * through QShop, so the whole suite follows exactly the same client preference.
 */
public final class SellBoxSurface {
    public static final int HOVER = 1, SELECTED = 2, DISABLED = 4, FOCUSED = 8;
    private static final String API = "com.qshop.client.presentation.ShopUi";
    private static final Links LINKS = link();
    private static final MethodHandle WORKSPACE = linkWorkspace();
    private static final MethodHandle GLASS = optional("panelGlass",MethodType.methodType(boolean.class,
            GuiGraphics.class,int.class,int.class,int[].class));
    private static final MethodHandle SECTION = optional("sectionHeader",MethodType.methodType(boolean.class,
            GuiGraphics.class,Component.class,int.class,int.class,int.class,int.class,double.class,int[].class));
    private static final MethodHandle INPUT = optional("inputField",MethodType.methodType(EditBox.class,
            Font.class,int.class,int.class,int.class,int.class,Component.class,int.class));
    private static boolean incompatible;
    private SellBoxSurface() {}

    private record Links(MethodHandle enabled, MethodHandle draw, MethodHandle text, MethodHandle color, MethodHandle metric, MethodHandle close) {}

    private static Links link() {
        try {
            Class<?> api = Class.forName(API, false, SellBoxSurface.class.getClassLoader());
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            return new Links(lookup.findStatic(api, "enabled", MethodType.methodType(boolean.class)),
                    lookup.findStatic(api, "draw", MethodType.methodType(boolean.class, GuiGraphics.class,
                            String.class, int.class, int.class, int.class, int.class, int.class)),
                    lookup.findStatic(api, "text", MethodType.methodType(boolean.class, GuiGraphics.class,
                            Component.class, int.class, int.class, int.class, int.class, String.class,
                            boolean.class, int.class)),
                    lookup.findStatic(api, "color", MethodType.methodType(int.class, String.class, int.class)),
                    lookup.findStatic(api, "metric", MethodType.methodType(int.class, String.class, int.class)),
                    lookup.findStatic(api, "closeScreen", MethodType.methodType(void.class)));
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | LinkageError | SecurityException incompatible) {
            LogUtils.getLogger().warn("Optional QShop UI interface unavailable; using native SellBox screens.", incompatible);
            return null;
        }
    }
    private static MethodHandle optional(String name,MethodType type) {
        try {
            Class<?> api=Class.forName(API,false,SellBoxSurface.class.getClassLoader());
            return MethodHandles.publicLookup().findStatic(api,name,type);
        } catch(ReflectiveOperationException|LinkageError|SecurityException absent) {return null;}
    }
    private static MethodHandle linkWorkspace() {
        try {
            Class<?> api=Class.forName(API,false,SellBoxSurface.class.getClassLoader());
            Class<?> i=int.class;
            return MethodHandles.publicLookup().findStatic(api,"workspace",
                    MethodType.methodType(int[].class,i,i,i,i,i,i,i,i,i,i,i,i));
        } catch(ReflectiveOperationException|LinkageError|SecurityException absent) {return null;}
    }
    public static SellBoxWorkspace layout(int w,int h,boolean command,int claimWidth,int unitWidth,int lineHeight) {
        if(WORKSPACE==null||GLASS==null||SECTION==null||!enabled())return null;
        int p=metric("contentPadding",8),gutter=metric("paneGap",12),q=metric("peerGap",4),
                section=metric("sectionGap",8),outer=metric("outerMargin",8);
        int head=metric("heading",lineHeight),body=metric("body",lineHeight),control=Math.max(16,metric("controlHeight",2*body+6));
        try {
            for(int compact=0;compact<3;compact++){
                int pad=Math.max(1,p-compact*2),gap=Math.max(1,q-compact),
                        paneGap=Math.max(2,gutter-compact*3), margin=Math.max(1,outer-compact);
                int cap=Math.max(12,head+gap),hdr=Math.max(control,head+4)+2*pad;
                int[] raw=(int[])WORKSPACE.invokeExact(w,h,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
                if(raw!=null&&raw.length==24&&raw[0]==1&&!command){
                    hdr=Math.max(12,head)+Math.max(control,lineHeight+4)+gap+2*pad;
                    raw=(int[])WORKSPACE.invokeExact(w,h,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
                }
                var layout=SellBoxWorkspace.resolve(raw,w,h,command,pad,paneGap,gap,section,margin,lineHeight,head,body,control,metric("lineHeight",13),claimWidth,unitWidth);
                if(layout!=null)return layout;
            }
            return null;
        }catch(Throwable fault){failed(fault);return null;}
    }

    private static int[] tuples(SellBoxOwnerForm.Rect... r){
        int[] out=new int[r.length*4];
        for(int i=0;i<r.length;i++){
            out[i*4]=r[i].x();out[i*4+1]=r[i].y();out[i*4+2]=r[i].w();out[i*4+3]=r[i].h();
        }
        return out;
    }
    /** Actual screen-space rectangles only. Called once in native renderBg before all foreground. */
    public static boolean glass(GuiGraphics g,int screenW,int screenH,SellBoxWorkspace w,boolean settings){
        if(GLASS==null||!enabled())return false;
        int[] rects;
        if(settings){
            var s=w.settings();
            rects=s.lanes()==1?tuples(w.header(),s.panel(0)):tuples(w.header(),s.panel(0),s.panel(1));
        }else rects=tuples(w.header(),w.salePane(),w.playerPane());
        try{return (boolean)GLASS.invokeExact(g,screenW,screenH,rects);}
        catch(Throwable fault){return failed(fault);}
    }
    public static boolean label(GuiGraphics g,Component value,SellBoxOwnerForm.Rect r,String role) {
        return text(g,value,r.x(),r.y(),r.w(),r.h(),role,false,color(role.equals("description")?"description":"text",-1));
    }
    /** Use the shared fixed physical header. The available blank peer/panel padding may supply
     * its additional paint height, without changing any real slot or widget coordinate. */
    public static boolean section(GuiGraphics g,Component label,SellBoxOwnerForm.Rect r,
                                  SellBoxOwnerForm.Rect pane,int top,int bottom,boolean reservePad,
                                  SellBoxOwnerForm.Rect... controls){
        if(SECTION==null||!enabled())return false;
        int needed=metric("heading",12)+2*((metric("contentPadding",8)+1)/2);
        int extra=Math.max(0,needed-r.h()),y=r.y()-extra/2,h=r.h()+extra;
        if(y<top||y+h>bottom)return false;
        int x=reservePad?pane.x():r.x(),width=reservePad?pane.w():r.w();
        try{return (boolean)SECTION.invokeExact(g,label,x,y,width,h,1.0,tuples(controls));}
        catch(Throwable fault){return failed(fault);}
    }
    public static void header(GuiGraphics g,SellBoxWorkspace w,Component title) {
        var r=w.title();var p=w.header();
        int bottom=w.itemsTab()!=null&&w.stacked()?w.itemsTab().y():p.y()+p.h();
        boolean painted=w.itemsTab()==null?section(g,title,r,p,p.y(),bottom,true):
                section(g,title,r,p,p.y(),bottom,true,w.itemsTab(),w.ownerTab());
        if(!painted)label(g,title,r,"heading");
    }
    public static void workspaceInventory(GuiGraphics g,AbstractContainerMenu menu,SellBoxWorkspace w,boolean command) {
        Component sale=Component.translatable("qshop_sellbox.workspace.sale");
        Component player=Component.translatable("container.inventory");
        var a=w.saleCaption();var b=w.playerCaption();
        int capGap=Math.max(1,metric("peerGap",4));
        if(!section(g,sale,a,w.salePane(),w.salePane().y(),a.y()+a.h()+capGap,true))label(g,sale,a,"heading");
        if(!section(g,player,b,w.playerPane(),w.playerPane().y(),b.y()+b.h()+capGap,true))label(g,player,b,"heading");
        for(Slot slot:menu.slots)if(slot.isActive())
            draw(g,"slot",w.root().x()+slot.x-1,w.root().y()+slot.y-1,18,18,0);
    }
    /** Optional REAL native edit widget supplied by the compatible library. */
    public static EditBox inputField(Font font,SellBoxOwnerForm.Rect r,Component name){
        if(INPUT==null||!enabled()||r.w()<10||r.h()<10)return null;
        int cap=metric("body",8);
        try{return (EditBox)INPUT.invokeExact(font,r.x(),r.y(),r.w(),r.h(),name,cap);}
        catch(Throwable fault){failed(fault);return null;}
    }

    private static boolean failed(Throwable cause) {
        // Do not mask VM errors, interruption, assertion errors or renderer defects.
        if (cause instanceof LinkageError) {
            incompatible = true;
            LogUtils.getLogger().warn("Optional QShop UI is incompatible; falling back to native SellBox screens.", cause);
            return false;
        }
        if (cause instanceof RuntimeException runtime) throw runtime;
        if (cause instanceof Error error) throw error;
        throw new IllegalStateException("QShop client UI adapter failed", cause);
    }
    public static boolean enabled() {
        if (LINKS == null || incompatible) return false;
        try { return (boolean) LINKS.enabled().invokeExact(); }
        catch (Throwable t) { return failed(t); }
    }
    public static boolean draw(GuiGraphics g, String role, int x, int y, int w, int h, int state) {
        if (LINKS == null || incompatible || w <= 0 || h <= 0) return false;
        try { return (boolean) LINKS.draw().invokeExact(g, role, x, y, w, h, state); }
        catch (Throwable t) { return failed(t); }
    }
    public static boolean text(GuiGraphics g, Component value, int x, int y, int w, int h,
                               String role, boolean centered, int color) {
        if (LINKS == null || incompatible || w <= 0 || h <= 0) return false;
        try { return (boolean) LINKS.text().invokeExact(g, value, x, y, w, h, role, centered, color); }
        catch (Throwable t) { return failed(t); }
    }
    public static int color(String role, int legacy) {
        if (LINKS == null || incompatible) return legacy;
        try { return (int) LINKS.color().invokeExact(role, legacy); }
        catch (Throwable t) { failed(t); return legacy; }
    }

    public static int metric(String role, int fallback) {
        if (LINKS == null || incompatible) return fallback;
        try { return (int) LINKS.metric().invokeExact(role, fallback); }
        catch (Throwable t) { failed(t); return fallback; }
    }

    public static void closeScreen() {
        if (LINKS == null || incompatible) return;
        try { LINKS.close().invokeExact(); }
        catch (Throwable t) { failed(t); }
    }

    /** Frame and slots are presentation only. The original menu owns all 63 Slot objects. */
    public static boolean inventory(GuiGraphics g, AbstractContainerMenu menu, int x, int y, int w, int h) {
        if (!draw(g, "panel", x, y, w, h, 0)) return false;
        for (Slot slot : menu.slots) {
            if (slot.isActive()) draw(g, "slot", x + slot.x - 1, y + slot.y - 1, 18, 18, 0);
        }
        return true;
    }
}
