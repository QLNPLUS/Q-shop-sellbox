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
    private static final MethodHandle PANEL_HEADER = optional("panelHeader",MethodType.methodType(boolean.class,
            GuiGraphics.class,Component.class,int.class,int.class,int.class,int.class,double.class,int[].class));
    private static final MethodHandle INPUT = optional("inputField",MethodType.methodType(EditBox.class,
            Font.class,int.class,int.class,int.class,int.class,Component.class,int.class));
    private static final MethodHandle DENSITY=optional("densityCandidates",MethodType.methodType(int[][].class,double.class,boolean.class));
    private static final MethodHandle CONTROL=optional("controlHeight",MethodType.methodType(int.class,double.class));
    private static final MethodHandle HEADING=optional("headingCap",MethodType.methodType(int.class,double.class));
    private static final MethodHandle LINE=optional("descriptionLineHeight",MethodType.methodType(int.class,double.class));
    private static final MethodHandle PANEL=optional("panelPlan",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class));
    private static final MethodHandle ROWS=optional("formRows",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int[].class,int[].class));
    private static final MethodHandle PEERS=optional("equalPeers",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,String.class));
    private static final MethodHandle FILL=optional("fillPeers",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class));
    private static final MethodHandle ANCHORED=optional("anchoredRow",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int[].class,int[].class,int[].class,int[].class,int[].class));
    private static final MethodHandle TEXT_WIDTH=optional("textWidth",MethodType.methodType(int.class,Component.class,String.class,double.class));
    private static final MethodHandle THUMB=optional("scrollThumb",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class));
    private static final MethodHandle OFFSET=optional("scrollOffset",MethodType.methodType(int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,double.class,double.class));
    public static int[][] densities(){
        if(!enabled())return new int[0][];
        try{int[][] p=(int[][])DENSITY.invokeExact(1.0,true);return p==null?new int[0][]:p;}catch(Throwable t){failed(t);return new int[0][];}
    }
    public static int densitySignature(){return java.util.Arrays.deepHashCode(densities());}
    private static int resolved(MethodHandle method){
        try{return (int)method.invokeExact(1.0);}catch(Throwable t){failed(t);return 0;}
    }
    private static final SellBoxSettingsLayout.Geometry GEOMETRY=new SellBoxSettingsLayout.Geometry(){
        public int[] panel(SellBoxOwnerForm.Rect r,int p,int hit,int head,int after,int foot,int before){
            if(!enabled())return null;
            try{return (int[])PANEL.invokeExact(r.x(),r.y(),r.w(),r.h(),p,hit,head,after,foot,before);}
            catch(Throwable t){failed(t);return null;}
        }
        public int[] rows(SellBoxOwnerForm.Rect r,int offset,int[] h,int[] g){
            if(!enabled())return null;
            try{return (int[])ROWS.invokeExact(r.x(),r.y(),r.w(),r.h(),offset,h,g);}
            catch(Throwable t){failed(t);return null;}
        }
        public int[] peers(SellBoxOwnerForm.Rect r,int count,int gap,int minimum,int preferred,String align){
            if(!enabled())return null;
            try{return (int[])PEERS.invokeExact(r.x(),r.y(),r.w(),r.h(),count,gap,minimum,preferred,align);}
            catch(Throwable t){failed(t);return null;}
        }
        public int[] fill(SellBoxOwnerForm.Rect r,int count,int gap,int minimum){
            if(!enabled())return null;
            try{return (int[])FILL.invokeExact(r.x(),r.y(),r.w(),r.h(),count,gap,minimum);}
            catch(Throwable t){failed(t);return null;}
        }
        public int[] anchor(SellBoxOwnerForm.Rect r,int gap,int[] min,int[] pref,int[] max,int[] flags,int[] heights){
            if(!enabled())return null;
            try{return (int[])ANCHORED.invokeExact(r.x(),r.y(),r.w(),r.h(),gap,min,pref,max,flags,heights);}
            catch(Throwable t){failed(t);return null;}
        }
        public int[] thumb(SellBoxOwnerForm.Rect r,int visible,int content,int offset){
            if(!enabled())return null;
            try{return (int[])THUMB.invokeExact(r.x(),r.y(),r.w(),r.h(),visible,content,offset);}
            catch(Throwable t){failed(t);return null;}
        }
        public int offset(SellBoxOwnerForm.Rect r,int visible,int content,int at,double coordinate,double grab){
            if(!enabled())return at;
            try{return (int)OFFSET.invokeExact(r.x(),r.y(),r.w(),r.h(),visible,content,at,coordinate,grab);}
            catch(Throwable t){failed(t);return at;}
        }
    };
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
    public static int textWidth(Component c){
        if(!enabled())return 0;
        try{return (int)TEXT_WIDTH.invokeExact(c,"body",1.0);}catch(Throwable t){failed(t);return 0;}
    }
    public static SellBoxWorkspace layout(int w,int h,boolean command,int claimWidth,int unitWidth,int lineHeight) {
        if(!enabled())return null;
        try {
            for(int[] profile:densities()){
                if(profile==null||profile.length!=8)continue;
                int pad=profile[0],paneGap=profile[1],section=profile[2],gap=profile[3],rail=profile[4],margin=profile[5];
                int head=resolved(HEADING),body=profile[6],control=Math.max(lineHeight+4,resolved(CONTROL)),
                    hairline=1,reserve=gap+hairline,band=SellBoxWorkspace.headerBand(head,gap,hairline);
                int desc=resolved(LINE);if(head<=0||desc<=0)continue;
                int cap=band+gap,hdr=(command?band:SellBoxWorkspace.topBand(head,control,gap,hairline))+2*pad;
                int[] raw=(int[])WORKSPACE.invokeExact(w,h,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
                if(raw!=null&&raw.length==24&&raw[0]==1&&!command){
                    hdr=band+control+gap+2*pad;
                    raw=(int[])WORKSPACE.invokeExact(w,h,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
                }
                var layout=SellBoxWorkspace.resolve(raw,w,h,command,pad,paneGap,gap,section,margin,lineHeight,head,body,control,desc,band,reserve,claimWidth,unitWidth,rail,Math.max(textWidth(Component.translatable("qshop_sellbox.tab.items")),textWidth(Component.translatable("qshop_sellbox.tab.settings"))),GEOMETRY);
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
    /** Formal header band: the supplied rect is already the actual content rect,
     * so no expansion or repeated padding. The shared painter owns its below-line. */
    public static boolean panelHeader(GuiGraphics g,Component label,SellBoxOwnerForm.Rect r,
                                      SellBoxOwnerForm.Rect... controls){
        if(PANEL_HEADER==null||!enabled())return false;
        try{return (boolean)PANEL_HEADER.invokeExact(g,label,r.x(),r.y(),r.w(),r.h(),1.0,tuples(controls));}
        catch(Throwable fault){return failed(fault);}
    }
    public static void header(GuiGraphics g,SellBoxWorkspace w,Component title) {
        var r=w.title();
        boolean painted=w.itemsTab()==null?panelHeader(g,title,r):panelHeader(g,title,r,w.itemsTab(),w.ownerTab());
        if(!painted){
            var safe=w.itemsTab()!=null&&!w.stacked()?new SellBoxOwnerForm.Rect(r.x(),r.y(),
                    Math.max(1,w.itemsTab().x()-r.x()-metric("peerGap",4)),r.h()):r;
            label(g,title,safe,"heading");
        }
    }
    public static void workspaceInventory(GuiGraphics g,AbstractContainerMenu menu,SellBoxWorkspace w,boolean command) {
        Component sale=Component.translatable("qshop_sellbox.workspace.sale");
        Component player=Component.translatable("container.inventory");
        var a=w.saleCaption();var b=w.playerCaption();
        if(!panelHeader(g,sale,a))label(g,sale,a,"heading");
        if(!panelHeader(g,player,b))label(g,player,b,"heading");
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
        if (LINKS == null || incompatible||WORKSPACE==null||GLASS==null||PANEL_HEADER==null||INPUT==null||DENSITY==null||CONTROL==null||HEADING==null||LINE==null||PANEL==null||ROWS==null||PEERS==null||FILL==null||ANCHORED==null||TEXT_WIDTH==null||THUMB==null||OFFSET==null) return false;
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
