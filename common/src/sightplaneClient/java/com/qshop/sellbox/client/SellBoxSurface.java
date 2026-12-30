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
    private static final MethodHandle PHYSICAL_FONT=optional("fontRoleTokensPx",MethodType.methodType(int[].class));
    private static final MethodHandle PROJECTED_FONT=optional("fontRoleTokens",MethodType.methodType(int[].class,double.class));
    private static final MethodHandle FORMAL_HEADER=optional("formalHeaderHeight",MethodType.methodType(int.class,double.class,int.class));
    private static final MethodHandle WRAP=optional("wrap",MethodType.methodType(java.util.List.class,Component.class,int.class,String.class,double.class));
    private static final MethodHandle WRAPPED_LINE=optional("wrappedLine",MethodType.methodType(boolean.class,GuiGraphics.class,net.minecraft.util.FormattedCharSequence.class,int.class,int.class,int.class,int.class,String.class,int.class,double.class));
    private static final MethodHandle PANEL=optional("panelPlan",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class));
    private static final MethodHandle ROWS=optional("formRows",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int[].class,int[].class));
    private static final MethodHandle PEERS=optional("equalPeers",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,String.class));
    private static final MethodHandle FILL=optional("fillPeers",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class));
    private static final MethodHandle ANCHORED=optional("anchoredRow",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int[].class,int[].class,int[].class,int[].class,int[].class));
    private static final MethodHandle TEXT_WIDTH=optional("textWidth",MethodType.methodType(int.class,Component.class,String.class,double.class));
    private static final MethodHandle THUMB=optional("scrollThumb",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class));
    private static final MethodHandle OFFSET=optional("scrollOffset",MethodType.methodType(int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,double.class,double.class));
    // The V2 port is additive; old core still uses the proven V1 geometry.
    private static final MethodHandle FORM_DENSITY=optional("formalDensityCandidates",MethodType.methodType(int[][].class,double.class,boolean.class));
    private static final MethodHandle FORM_METRICS=optional("formalMetrics",MethodType.methodType(int[].class,double.class,int[].class,int.class));
    private static final MethodHandle FORM_TRAILING=optional("formalTrailing",MethodType.methodType(int[].class,int[].class,int.class,int.class,int[].class,int[].class));
    private static final MethodHandle FORM_FRAME=optional("formColumnsFrame",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class));
    private static final MethodHandle FORM_PROBE=optional("formColumnsProbe",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class));
    private static final MethodHandle FORM_COLUMNS=optional("formColumnsPlan",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int[].class,int[].class,int[].class,int[].class));
    private static final MethodHandle FORM_PAINT=optional("formalHeaderV2",MethodType.methodType(boolean.class,GuiGraphics.class,Component.class,int[].class,int[].class,double.class,int.class,int[].class));
    private static final MethodHandle FORM_FITS=optional("formalHeaderFits",MethodType.methodType(boolean.class,Component.class,int[].class,int[].class,double.class,int.class,int[].class));
    private static boolean formalAvailable(){return FORM_DENSITY!=null&&FORM_METRICS!=null&&FORM_TRAILING!=null&&FORM_FRAME!=null&&FORM_PROBE!=null&&FORM_COLUMNS!=null&&FORM_PAINT!=null&&FORM_FITS!=null;}
    private static int[][] formalDensities(){
        if(!formalAvailable()||!enabled())return new int[0][];
        try{int[][] p=(int[][])FORM_DENSITY.invokeExact(1.0,true);return p==null?new int[0][]:p;}catch(Throwable t){failed(t);return new int[0][];}
    }
    private static int[][] settingsDensities(){int[][] p=formalDensities();return p.length>0?p:densities();}
    public static int[][] densities(){
        if(!enabled())return new int[0][];
        try{int[][] p=(int[][])DENSITY.invokeExact(1.0,true);return p==null?new int[0][]:p;}catch(Throwable t){failed(t);return new int[0][];}
    }
    private static int[] fontRoles(boolean physical){
        if(!enabled())return new int[0];
        try{int[] f=physical?(int[])PHYSICAL_FONT.invokeExact():(int[])PROJECTED_FONT.invokeExact(1.0);return f==null?new int[0]:f;}
        catch(Throwable t){failed(t);return new int[0];}
    }
    public static int densitySignature(){return 31*(31*java.util.Arrays.deepHashCode(settingsDensities())+java.util.Arrays.hashCode(fontRoles(true)))+java.util.Arrays.hashCode(fontRoles(false));}
    private static int formalHeader(int trailing){
        if(!enabled())return 0;
        try{return (int)FORMAL_HEADER.invokeExact(1.0,trailing);}catch(Throwable t){failed(t);return 0;}
    }
    private static final SellBoxSettingsLayout.Geometry GEOMETRY=new SellBoxSettingsLayout.Geometry(){
        public int[] formalMetrics(int[] controls,int insetPx){
            if(!formalAvailable()||!enabled())return null;
            try{return (int[])FORM_METRICS.invokeExact(1.0,controls,insetPx);}catch(Throwable t){failed(t);return null;}
        }
        public int[] formalTrailing(SellBoxOwnerForm.Rect band,int rowH,int peer,int[] widths,int[] heights){
            if(!formalAvailable()||!enabled())return null;
            try{return (int[])FORM_TRAILING.invokeExact(tuples(band),rowH,peer,widths,heights);}catch(Throwable t){failed(t);return null;}
        }
        public int[] formFrame(int sw,int sh,int pl,int pr,int ml,int mr,int pad,int gutter,int outer,int band,int after,int rail,int total){
            if(!formalAvailable()||!enabled())return null;
            try{return (int[])FORM_FRAME.invokeExact(sw,sh,pl,pr,ml,mr,pad,gutter,outer,band,after,0,0,rail,total);}catch(Throwable t){failed(t);return null;}
        }
        public int[] formProbe(SellBoxOwnerForm.Rect r,int gutter,int ml,int mr,int section){
            if(!formalAvailable()||!enabled())return null;
            try{return (int[])FORM_PROBE.invokeExact(r.x(),r.y(),r.w(),r.h(),gutter,ml,mr,section);}catch(Throwable t){failed(t);return null;}
        }
        public int[] formColumns(SellBoxOwnerForm.Rect r,int gutter,int ml,int mr,int section,int offset,int[] ah,int[] ag,int[] bh,int[] bg){
            if(!formalAvailable()||!enabled())return null;
            try{return (int[])FORM_COLUMNS.invokeExact(r.x(),r.y(),r.w(),r.h(),gutter,ml,mr,section,offset,ah,ag,bh,bg);}catch(Throwable t){failed(t);return null;}
        }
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

    private record Links(MethodHandle enabled, MethodHandle draw, MethodHandle text, MethodHandle color, MethodHandle close) {}

    private static Links link() {
        try {
            Class<?> api = Class.forName(API, false, SellBoxSurface.class.getClassLoader());
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            return new Links(lookup.findStatic(api, "worldBackdropEnabled", MethodType.methodType(boolean.class)),
                    lookup.findStatic(api, "draw", MethodType.methodType(boolean.class, GuiGraphics.class,
                            String.class, int.class, int.class, int.class, int.class, int.class)),
                    lookup.findStatic(api, "text", MethodType.methodType(boolean.class, GuiGraphics.class,
                            Component.class, int.class, int.class, int.class, int.class, String.class,
                            boolean.class, int.class)),
                    lookup.findStatic(api, "color", MethodType.methodType(int.class, String.class, int.class)),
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
    @SuppressWarnings("unchecked")
    private static java.util.List<net.minecraft.util.FormattedCharSequence> wrap(Component text,int width,String role){
        if(!enabled()||width<1)return java.util.List.of();
        try{return (java.util.List<net.minecraft.util.FormattedCharSequence>)WRAP.invokeExact(text,width,role,1.0);}
        catch(Throwable t){failed(t);return java.util.List.of();}
    }
    private static int lines(int width,String role,String... keys){
        int n=1;
        for(String key:keys)n=Math.max(n,wrap(Component.translatable(key),width,role).size());
        return n;
    }
    private static SellBoxSettingsLayout.CopyBudget copyBudget(int width,int glyph,int peer){return copyBudget(width,width,glyph,peer);}
    /** Two real column widths from the library's probe; wrapping remains
     * the actual font runner and no line is estimated from a former pane. */
    private static SellBoxSettingsLayout.CopyBudget copyBudget(int leftW,int rightW,int glyph,int peer){
        int width=rightW;
        int modeWidth=Math.max(textWidth(Component.translatable("qshop_sellbox.mode.interval")),textWidth(Component.translatable("qshop_sellbox.mode.closed_gui")))+2*peer;
        boolean stacked=(width-peer)/2<modeWidth;
        int modeTextWidth=Math.max(1,(stacked?width:(width-peer)/2)-2*peer);
        int checkboxWidth=Math.max(1,leftW-glyph-peer);
        return new SellBoxSettingsLayout.CopyBudget(stacked,lines(modeTextWidth,"body","qshop_sellbox.mode.interval","qshop_sellbox.mode.closed_gui"),
            lines(width,"body","qshop_sellbox.setting.mode"),lines(width,"body","qshop_sellbox.setting.interval"),
            lines(leftW,"description","qshop_sellbox.workspace.editable","qshop_sellbox.workspace.read_only"),
            lines(leftW,"description","qshop_sellbox.workspace.access_note"),
            lines(width,"description","qshop_sellbox.workspace.interval_note","qshop_sellbox.workspace.close_note"),
            lines(width,"description","qshop_sellbox.workspace.trigger_note"),
            lines(leftW,"description","qshop_sellbox.workspace.notify_note"),
            lines(checkboxWidth,"body","qshop_sellbox.setting.owner_only_open.short"),
            lines(checkboxWidth,"body","qshop_sellbox.setting.action_bar"),
            lines(checkboxWidth,"body","qshop_sellbox.setting.chat"));
    }
    /** Same body cap and actual wrap receipts for labels and button copy. */
    public static boolean bodyLines(GuiGraphics g,Component c,SellBoxOwnerForm.Rect r,int color,int lineHeight,boolean center){
        if(!enabled()||r.w()<1||r.h()<1||lineHeight<1)return false;
        var lines=wrap(c,r.w(),"body");
        if(lines.size()<=1)return text(g,c,r.x(),r.y(),r.w(),r.h(),"body",center,color);
        if((long)lines.size()*lineHeight>r.h())return false;
        int[] fit=GEOMETRY.anchor(r,0,new int[]{1},new int[]{1},new int[]{r.w()},new int[]{1},new int[]{lines.size()*lineHeight});
        if(fit==null||fit.length!=4)return false;
        var b=new SellBoxOwnerForm.Rect(fit[0],fit[1],fit[2],fit[3]);
        int[] heights=new int[lines.size()],gaps=new int[lines.size()];java.util.Arrays.fill(heights,lineHeight);
        int[] receipt=GEOMETRY.rows(b,0,heights,gaps);
        if(receipt==null||receipt.length!=3+4*lines.size())return false;
        try{
            for(int n=0;n<lines.size();n++){
                int i=3+4*n;
                if(!(boolean)WRAPPED_LINE.invokeExact(g,lines.get(n),receipt[i],receipt[i+1],receipt[i+2],receipt[i+3],"body",color,1.0))return false;
            }
            return true;
        }catch(Throwable t){return failed(t);}
    }
    public static SellBoxWorkspace layout(int w,int h,boolean command,int claimWidth,int unitWidth,int lineHeight) {
        return layout(w,h,command,claimWidth,unitWidth,lineHeight,Component.translatable("qshop_sellbox.tab.settings"));
    }
    public static SellBoxWorkspace layout(int w,int h,boolean command,int claimWidth,int unitWidth,int lineHeight,Component title) {
        if(!enabled())return null;
        int[] roles=fontRoles(false);if(roles.length!=9||fontRoles(true).length!=9)return null;
        try {
            for(int[] profile:command?densities():settingsDensities()){
                if(profile==null||(profile.length!=8&&profile.length!=9))continue;
                int densityPx=profile.length==9?profile[8]:0;
                int pad=profile[0],paneGap=profile[1],section=profile[2],gap=profile[3],rail=profile[4],margin=profile[5];
                if(profile[6]!=roles[1]||profile[7]!=roles[3])continue;
                int head=roles[0],body=roles[1],control=Math.max(lineHeight+4,roles[7]),reserve=gap+1,
                    band=formalHeader(0),desc=roles[6],topBand=Math.max(formalHeader(control),control+reserve);
                if(band<=0||desc<=0)continue;
                int cap=band+gap,hdr=(command?band:topBand)+2*pad;
                int[] raw=(int[])WORKSPACE.invokeExact(w,h,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
                if(raw!=null&&raw.length==24&&raw[0]==1&&!command){
                    hdr=band+control+gap+2*pad;
                    raw=(int[])WORKSPACE.invokeExact(w,h,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
                }
                if(raw==null||raw.length!=24)continue;
                int[] content=GEOMETRY.panel(new SellBoxOwnerForm.Rect(raw[9],raw[10],raw[11],raw[12]),pad,0,0,0,0,0);
                if(content==null||content.length!=20)continue;
                var copy=command?new SellBoxSettingsLayout.CopyBudget(false,1,1,1,1,1,1,1,1,1,1,1):copyBudget(content[2],body,gap);
                int tabWidth=Math.max(textWidth(Component.translatable("qshop_sellbox.tab.items")),textWidth(Component.translatable("qshop_sellbox.tab.settings")));
                SellBoxWorkspace.FormalPage form=null;
                if(!command&&densityPx!=0){
                    form=SellBoxWorkspace.formal(w,h,pad,paneGap,gap,section,margin,rail,lineHeight,body,control,desc,claimWidth,unitWidth,tabWidth,densityPx,(l,r)->copyBudget(l,r,body,gap),GEOMETRY);
                    if(form==null||!formalFits(form,title))continue;
                }
                var layout=SellBoxWorkspace.resolve(raw,w,h,command,pad,paneGap,gap,section,margin,lineHeight,head,body,control,desc,band,reserve,claimWidth,unitWidth,rail,tabWidth,copy,GEOMETRY,form);
                if(layout!=null)return layout;
            }
            return null;
        }catch(Throwable fault){failed(fault);return null;}
    }

    /** Same approved form rows and shared typography, independent of any
     * native inventory geometry or host free-layout/preset. */
    public static SellBoxWorkspace modalLayout(int w,int h,int claimWidth,int unitWidth,int lineHeight){
        return modalLayout(w,h,claimWidth,unitWidth,lineHeight,Component.translatable("qshop_sellbox.tab.settings"));
    }
    public static SellBoxWorkspace modalLayout(int w,int h,int claimWidth,int unitWidth,int lineHeight,Component title){
        if(!enabled())return null;
        int[] roles=fontRoles(false);if(roles.length!=9||fontRoles(true).length!=9)return null;
        for(int[] profile:settingsDensities()){
            if(profile==null||(profile.length!=8&&profile.length!=9)||profile[6]!=roles[1]||profile[7]!=roles[3])continue;
            int densityPx=profile.length==9?profile[8]:0;
            int pad=profile[0],gutter=profile[1],section=profile[2],gap=profile[3],rail=profile[4],outer=profile[5],
                body=roles[1],control=Math.max(lineHeight+4,roles[7]),band=formalHeader(0),desc=roles[6],
                topBand=Math.max(formalHeader(control),control+gap+1);
            if(densityPx!=0){
                int tabWidth=Math.max(textWidth(Component.translatable("gui.back")),textWidth(Component.translatable("qshop_sellbox.tab.settings")));
                var f=SellBoxWorkspace.formal(w,h,pad,gutter,gap,section,outer,rail,lineHeight,body,control,desc,claimWidth,unitWidth,tabWidth,densityPx,(l,r)->copyBudget(l,r,body,gap),GEOMETRY);
                if(f!=null&&formalFits(f,title))return SellBoxWorkspace.modalFormal(f);
                continue;
            }
            int minContent=Math.max(20+claimWidth+4*gap+body*2,24+unitWidth+3*gap);
            int available=w-2*outer,preferred=Math.max(162,minContent);
            boolean stacked=available<2*(minContent+2*pad)+gutter;
            int totalW=Math.min(available,stacked?preferred+2*pad:2*(preferred+2*pad)+gutter);
            int content=(stacked?totalW:(totalW-gutter)/2)-2*pad;
            if(content<minContent)continue;
            var copy=copyBudget(content,body,gap);
            var modal=SellBoxWorkspace.modal(w,h,totalW,stacked,minContent,pad,gutter,gap,section,outer,lineHeight,body,control,desc,band,topBand,
                    claimWidth,unitWidth,rail,Math.max(textWidth(Component.translatable("gui.back")),textWidth(Component.translatable("qshop_sellbox.tab.settings"))),copy,GEOMETRY);
            if(modal!=null)return modal;
        }
        return null;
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
        if(settings&&w.formalPage()!=null)rects=tuples(w.formalPage().frame());
        else if(w.modal())rects=tuples(w.root());
        else if(settings){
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
    private static boolean formalHeaderFits(Component label,SellBoxOwnerForm.Rect r,int rowH,int densityPx,SellBoxOwnerForm.Rect... controls){
        if(!formalAvailable()||!enabled())return false;
        try{return (boolean)FORM_FITS.invokeExact(label,tuples(r),tuples(new SellBoxOwnerForm.Rect(r.x(),r.y(),r.w(),rowH)),1.0,densityPx,tuples(controls));}
        catch(Throwable fault){return failed(fault);}
    }
    private static boolean formalFits(SellBoxWorkspace.FormalPage f,Component title){
        if(!formalHeaderFits(title,f.band(),f.rowH(),f.densityPx(),f.itemsTab(),f.ownerTab()))return false;
        var set=f.settings();int[] zero={0,0};
        for(var field:new SellBoxSettingsLayout.Field[]{SellBoxSettingsLayout.Field.OWNER_TITLE,SellBoxSettingsLayout.Field.ACCESS_TITLE,SellBoxSettingsLayout.Field.SALE_TITLE,SellBoxSettingsLayout.Field.NOTIFY_TITLE}){
            Component label=Component.translatable(switch(field){
                case OWNER_TITLE->"qshop_sellbox.owner";case ACCESS_TITLE->"qshop_sellbox.workspace.privacy";
                case SALE_TITLE->"qshop_sellbox.workspace.sale_rules";default->"qshop_sellbox.workspace.notifications";
            });
            if(!formalHeaderFits(label,set.rect(field,zero),f.nestedRowH(),f.densityPx()))return false;
        }
        return true;
    }
    public static boolean formalHeader(GuiGraphics g,Component label,SellBoxOwnerForm.Rect r,int rowH,int densityPx,SellBoxOwnerForm.Rect... controls){
        if(!formalAvailable()||!enabled())return false;
        try{return (boolean)FORM_PAINT.invokeExact(g,label,tuples(r),tuples(new SellBoxOwnerForm.Rect(r.x(),r.y(),r.w(),rowH)),1.0,densityPx,tuples(controls));}
        catch(Throwable fault){return failed(fault);}
    }
    public static boolean settingsSectionHeader(GuiGraphics g,SellBoxWorkspace w,Component label,SellBoxOwnerForm.Rect r){
        var f=w.formalPage();
        return f!=null?formalHeader(g,label,r,f.nestedRowH(),f.densityPx()):panelHeader(g,label,r);
    }
    public static void header(GuiGraphics g,SellBoxWorkspace w,Component title){header(g,w,title,0);}
    public static void header(GuiGraphics g,SellBoxWorkspace w,Component title,int page) {
        var r=w.pageTitle(page);var item=w.pageTab(page,0);var options=w.pageTab(page,1);
        var form=page==1?w.formalPage():null;
        boolean painted=form!=null?formalHeader(g,title,r,form.rowH(),form.densityPx(),item,options):
                item==null?panelHeader(g,title,r):panelHeader(g,title,r,item,options);
        if(!painted){
            var safe=item!=null&&(form!=null||!w.stacked())?new SellBoxOwnerForm.Rect(r.x(),r.y(),
                    Math.max(1,item.x()-r.x()-w.settings().peer()),form==null?r.h():form.rowH()):r;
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
    public static EditBox inputField(Font font,SellBoxOwnerForm.Rect r,Component name,int cap){
        if(INPUT==null||!enabled()||r.w()<10||r.h()<10)return null;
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
        if (LINKS == null || incompatible||WORKSPACE==null||GLASS==null||PANEL_HEADER==null||INPUT==null||DENSITY==null||PHYSICAL_FONT==null||PROJECTED_FONT==null||FORMAL_HEADER==null||WRAP==null||WRAPPED_LINE==null||PANEL==null||ROWS==null||PEERS==null||FILL==null||ANCHORED==null||TEXT_WIDTH==null||THUMB==null||OFFSET==null) return false;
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
