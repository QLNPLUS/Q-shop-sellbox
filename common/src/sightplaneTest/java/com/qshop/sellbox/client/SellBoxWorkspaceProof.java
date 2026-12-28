package com.qshop.sellbox.client;

import dev.sightplane.ui.UiContainerWorkspace;
import dev.sightplane.ui.UiGeometry;
import dev.sightplane.ui.UiScale;
import dev.sightplane.ui.UiSectionHeader;
import dev.sightplane.ui.UiPanelContent;
import dev.sightplane.ui.UiAnchor;
import dev.sightplane.ui.UiFormViewport;
import dev.sightplane.ui.UiDensity;
import dev.sightplane.ui.UiFontScale;
import dev.sightplane.ui.UiScrollModel;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/** Tests the actual common geometry API and QShop's production native slot binder against
 * immutable coordinate-field, as in Minecraft; a CPU fixture, not a game client. */
public final class SellBoxWorkspaceProof {
    private static void require(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    private static Object call(String owner,String method,Class<?>[] types,Object... args){
        try{return Class.forName("dev.sightplane.ui."+owner).getMethod(method,types).invoke(null,args);}
        catch(ReflectiveOperationException e){throw new AssertionError("missing real formal library ABI",e);}
    }
    static SellBoxSettingsLayout.Geometry geometry(UiScale actualScale){
        return new SellBoxSettingsLayout.Geometry(){
            public int[] formalMetrics(int[] controls,int insetPx){
                return (int[])call("UiFormalHeader","bandForTransform",new Class[]{double.class,double.class,int[].class,int.class,int[].class},actualScale.guiScale(),1.0,controls,insetPx,actualScale.fontScale().tokensPx());
            }
            public int[] formalTrailing(SellBoxOwnerForm.Rect band,int rowH,int peer,int[] widths,int[] heights){
                return (int[])call("UiFormalHeader","trailingRects",new Class[]{int[].class,int.class,int.class,int[].class,int[].class},new int[]{band.x(),band.y(),band.w(),band.h()},rowH,peer,widths,heights);
            }
            public int[] formFrame(int sw,int sh,int pl,int pr,int ml,int mr,int pad,int gutter,int outer,int band,int after,int rail,int natural){
                Class<?>[] i=new Class<?>[15];java.util.Arrays.fill(i,int.class);
                return (int[])call("UiFormColumns","frameRects",i,sw,sh,pl,pr,ml,mr,pad,gutter,outer,band,after,0,0,rail,natural);
            }
            public int[] formProbe(SellBoxOwnerForm.Rect b,int gutter,int ml,int mr,int sec){
                Class<?>[] i=new Class<?>[8];java.util.Arrays.fill(i,int.class);
                return (int[])call("UiFormColumns","columnRects",i,b.x(),b.y(),b.w(),b.h(),gutter,ml,mr,sec);
            }
            public int[] formColumns(SellBoxOwnerForm.Rect b,int gutter,int ml,int mr,int sec,int at,int[] ah,int[] ag,int[] bh,int[] bg){
                return (int[])call("UiFormColumns","planRects",new Class[]{int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int[].class,int[].class,int[].class,int[].class},
                    b.x(),b.y(),b.w(),b.h(),gutter,ml,mr,sec,at,ah,ag,bh,bg);
            }
            public int[] panel(SellBoxOwnerForm.Rect r,int p,int rail,int head,int after,int foot,int before){
                return UiPanelContent.planRects(r.x(),r.y(),r.w(),r.h(),p,rail,head,after,foot,before);
            }
            public int[] rows(SellBoxOwnerForm.Rect r,int at,int[] h,int[] gaps){
                return UiFormViewport.planRects(r.x(),r.y(),r.w(),r.h(),at,h,gaps);
            }
            public int[] peers(SellBoxOwnerForm.Rect r,int count,int gap,int minimum,int preferred,String align){
                var peers=UiAnchor.equalPeers(actual(r),count,gap,minimum,preferred,UiAnchor.Align.valueOf(align)).orElse(java.util.List.of());
                int[] packed=new int[4*peers.size()];int i=0;
                for(var c:peers){packed[i++]=c.x();packed[i++]=c.y();packed[i++]=c.w();packed[i++]=c.h();}
                return packed;
            }
            public int[] fill(SellBoxOwnerForm.Rect r,int count,int gap,int minimum){
                var peers=UiAnchor.fillEqualPeers(actual(r),count,gap,minimum).orElse(java.util.List.of());
                int[] packed=new int[4*peers.size()];int i=0;
                for(var c:peers){packed[i++]=c.x();packed[i++]=c.y();packed[i++]=c.w();packed[i++]=c.h();}
                return packed;
            }
            public int[] anchor(SellBoxOwnerForm.Rect r,int gap,int[] min,int[] pref,int[] max,int[] flags,int[] heights){
                return UiAnchor.rowRects(r.x(),r.y(),r.w(),r.h(),gap,min,pref,max,flags,heights);
            }
            public int[] thumb(SellBoxOwnerForm.Rect r,int visible,int content,int at){
                var t=new UiScrollModel(visible,Math.max(visible,content),at).thumb(actual(r),UiScrollModel.Axis.VERTICAL,actualScale);
                return new int[]{t.x(),t.y(),t.w(),t.h()};
            }
            public int offset(SellBoxOwnerForm.Rect r,int visible,int content,int at,double coord,double grab){
                return new UiScrollModel(visible,Math.max(visible,content),at).offsetAt(actual(r),UiScrollModel.Axis.VERTICAL,actualScale,coord,grab);
            }
        };
    }
    static int measured(int px,double font,int scale){return Math.max(1,(int)Math.round(px*font/scale));}
    static int lines(int size,int width){return Math.max(1,(int)Math.ceil((double)size/Math.max(1,width)));}
    static SellBoxWorkspace layout(int width,int height,boolean command,UiDensity preference,int scale,double factor){
        var ui=new UiScale(scale,new UiFontScale(factor));var font=ui.fontScale();
        int[] roles=font.projected(scale);
        for(int[] profile:UiDensity.candidateTokensProjected(scale,true,preference,font)){
            int pad=profile[0],gap=profile[3],paneGap=profile[1],margin=profile[5],body=roles[1],
                head=roles[0],control=Math.max(13,roles[7]),desc=roles[6],reserve=gap+1;
            require(profile[6]==roles[1]&&profile[7]==roles[3],"density cannot alter typography");
            int band=UiSectionHeader.formalBandForTransform(scale,1,0,font.tokensPx());
            int top=Math.max(UiSectionHeader.formalBandForTransform(scale,1,control,font.tokensPx()),control+reserve);
            int cap=band+gap,hdr=(command?band:top)+2*pad;
            int[] raw=UiContainerWorkspace.fit(width,height,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
            if(raw!=null&&raw.length==24&&raw[0]==1&&!command){
                hdr=band+control+gap+2*pad;
                raw=UiContainerWorkspace.fit(width,height,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
            }
            if(raw==null||raw.length!=24)continue;
            int content=raw[11]-2*pad,modeText=measured(100,factor,scale);
            boolean stackModes=(content-gap)/2<modeText+2*gap;
            int modeWidth=(stackModes?content:(content-gap)/2)-2*gap,
                checkWidth=content-body-gap;
            // Stress copy widths with measured-length budgets; production uses
            // actual native font wrapping, which is exercised in game QA.
            var copy=new SellBoxSettingsLayout.CopyBudget(stackModes,lines(modeText,modeWidth),
                lines(measured(74,factor,scale),content),lines(measured(92,factor,scale),content),
                lines(measured(220,factor,scale),content),lines(measured(195,factor,scale),content),
                lines(measured(280,factor,scale),content),lines(measured(230,factor,scale),content),
                lines(measured(195,factor,scale),content),lines(measured(130,factor,scale),checkWidth),
                lines(measured(230,factor,scale),checkWidth),lines(measured(180,factor,scale),checkWidth));
            var r=SellBoxWorkspace.resolve(raw,width,height,command,pad,paneGap,gap,profile[2],margin,9,head,body,control,desc,band,reserve,measured(45,factor,scale),measured(52,factor,scale),profile[4],measured(68,factor,scale),copy,geometry(ui));
            if(r!=null)return r;
        }
        return null;
    }
    static SellBoxWorkspace modal(int w,int h,UiDensity preference,int scale,double factor){
        var ui=new UiScale(scale,new UiFontScale(factor));int[] roles=ui.fontScale().projected(scale);
        for(int[] t:UiDensity.candidateTokensProjected(scale,true,preference,ui.fontScale())){
            int pad=t[0],gutter=t[1],gap=t[3],outer=t[5],body=roles[1],control=Math.max(13,roles[7]),
                band=UiSectionHeader.formalBandForTransform(scale,1,0,ui.fontScale().tokensPx()),
                top=Math.max(UiSectionHeader.formalBandForTransform(scale,1,control,ui.fontScale().tokensPx()),control+gap+1),
                claim=measured(45,factor,scale),unit=measured(52,factor,scale),minContent=Math.max(20+claim+4*gap+body*2,24+unit+3*gap);
            int avail=w-2*outer,preferred=Math.max(162,minContent);boolean stacked=avail<2*(minContent+2*pad)+gutter;
            int total=Math.min(avail,stacked?preferred+2*pad:2*(preferred+2*pad)+gutter),content=(stacked?total:(total-gutter)/2)-2*pad;
            if(content<minContent)continue;
            int modeText=measured(100,factor,scale);boolean modes=(content-gap)/2<modeText+2*gap;
            int modeW=(modes?content:(content-gap)/2)-2*gap,checkW=content-body-gap;
            var copy=new SellBoxSettingsLayout.CopyBudget(modes,lines(modeText,modeW),
                lines(measured(74,factor,scale),content),lines(measured(92,factor,scale),content),
                lines(measured(220,factor,scale),content),lines(measured(195,factor,scale),content),
                lines(measured(280,factor,scale),content),lines(measured(230,factor,scale),content),
                lines(measured(195,factor,scale),content),lines(measured(130,factor,scale),checkW),
                lines(measured(230,factor,scale),checkW),lines(measured(180,factor,scale),checkW));
            var m=SellBoxWorkspace.modal(w,h,total,stacked,minContent,pad,gutter,gap,t[2],outer,9,body,control,roles[6],band,top,
                    claim,unit,t[4],measured(68,factor,scale),copy,geometry(ui));
            if(m!=null)return m;
        }
        return null;
    }
    static int ox(int i){int first=i<27?0:i<54?27:54;return 8+(i-first)%9*18;}
    static int oy(int i){int first=i<27?0:i<54?27:54;return (first==0?18:first==27?84:142)+(i-first)/9*18;}
    static AbstractContainerMenu fixture(){
        var m=new AbstractContainerMenu();for(int i=0;i<63;i++)m.slots.add(new Slot(ox(i),oy(i)));
        return m;
    }
    static void checkLayout(SellBoxWorkspace w,boolean command,UiScale gui){
        require(w!=null,"expected a viable workspace");
        require(command==(w.settings()==null),"settings presence");
        if(!command)checkSettings(w,gui);
        int[] cells=w.coordinates();require(cells.length==126,"63 slots");
        require(cells[2]-cells[0]==18&&cells[19]-cells[1]==18&&cells[56]-cells[54]==18&&cells[55+18]-cells[55]==18,"native pitch independent of typography");
        var sale=w.saleCaption();var player=w.playerCaption();
        proveHeader(w.title(),gui,w.itemsTab()==null?new SellBoxOwnerForm.Rect[0]:new SellBoxOwnerForm.Rect[]{w.itemsTab(),w.ownerTab()});
        proveHeader(sale,gui);proveHeader(player,gui);
        require(sale.x()==w.root().x()+cells[0]-1&&player.x()==w.root().x()+cells[54]-1,"title/slot left inset");
        require(sale.x()+sale.w()==w.root().x()+cells[16]+17&&player.x()+player.w()==w.root().x()+cells[70]+17,"title/slot right inset");
        require(w.root().y()+cells[1]-1-(sale.y()+sale.h())==w.root().y()+cells[55]-1-(player.y()+player.h()),"unequal pane title gaps");
        require(w.root().y()+cells[1]-1>sale.y()+sale.h(),"title line touches slot");
        if(!command){
            if(!w.stacked())require(w.itemsTab().y()+w.itemsTab().h()<w.title().y()+w.title().h(),"wide tabs overlap divider");
            else require(w.title().y()+w.title().h()<w.itemsTab().y(),"stacked tabs overlap divider");
        }
        var m=fixture();Slot[] refs=m.slots.toArray(Slot[]::new);
        var mount=new SellBoxWorkspaceMount();
        require(mount.mount(m,w),"mount failed");
        require(mount.matches(m),"applied integrity");
        for(int i=0;i<63;i++){
            require(m.slots.get(i)==refs[i],"not same slot");
            require(refs[i].x==cells[2*i]&&refs[i].y==cells[2*i+1],"native getter disagrees");
            for(int j=0;j<i;j++)require(Math.abs(cells[2*i]-cells[2*j])>=18
                    ||Math.abs(cells[2*i+1]-cells[2*j+1])>=18,"native 1px hover areas overlap");
        }
        require(mount.restore(m),"restore failed");
        for(int i=0;i<63;i++)require(refs[i].x==ox(i)&&refs[i].y==oy(i),"did not restore exactly");
    }
    static void checkSettings(SellBoxWorkspace w,UiScale gui){
        var s=w.settings();
        require(s.bodyCap()==gui.bodyCap()&&s.lineHeight()==gui.descriptionLineHeight(),"exact shared scaled input/body and line metrics");
        int[] offset={0,0};
        for(var field:SellBoxSettingsLayout.Field.values()){
            int lane=s.lane(field),max=s.maxScroll(lane);boolean reachable=false;
            for(int pos=0;pos<=max;pos++){
                offset[lane]=pos;
                if(s.fullyVisible(field,offset)){reachable=true;break;}
            }
            require(reachable,"setting never fully visible: "+field);
            offset[lane]=0;
        }
        for(int lane=0;lane<s.lanes();lane++){
            var rail=s.rail(lane);var thumb=s.thumb(lane,s.maxScroll(lane));
            var frame=s.panel(lane);var v=s.clip(lane);int p=v.x()-frame.x();
            require(v.y()-frame.y()==p&&frame.x()+frame.w()-v.x()-v.w()==p&&frame.y()+frame.h()-v.y()-v.h()==p,"canonical 4-side inset");
            require(rail.x()==v.x()+v.w()&&rail.x()+rail.w()<=frame.x()+frame.w(),"scroll hit inside common inset");
            require(s.scrollFromThumb(lane,rail.y())==0,"thumb minimum");
            require(s.scrollFromThumb(lane,thumb.y())==s.maxScroll(lane),"thumb end");
        }
        for(var pair:new SellBoxSettingsLayout.Field[][]{
            {SellBoxSettingsLayout.Field.OWNER_TITLE,SellBoxSettingsLayout.Field.IDENTITY},
            {SellBoxSettingsLayout.Field.ACCESS_TITLE,SellBoxSettingsLayout.Field.PRIVACY},
            {SellBoxSettingsLayout.Field.SALE_TITLE,SellBoxSettingsLayout.Field.MODE_LABEL},
            {SellBoxSettingsLayout.Field.NOTIFY_TITLE,SellBoxSettingsLayout.Field.ACTION_BAR}}){
            var h=s.rect(pair[0],offset);var next=s.rect(pair[1],offset);var clip=s.clip(s.lane(pair[0]));
            require(h.x()==clip.x()&&h.w()==clip.w(),"group header/content horizontal inset");
            if(pair[0]==SellBoxSettingsLayout.Field.OWNER_TITLE){
                var avatar=s.rect(SellBoxSettingsLayout.Field.AVATAR,offset);var claim=s.rect(SellBoxSettingsLayout.Field.CLAIM,offset);
                require(Math.min(next.y(),Math.min(avatar.y(),claim.y()))==h.y()+h.h()+s.peer(),"owner row starts at shared gap");
                require(next.x()-avatar.x()-avatar.w()==s.peer()&&claim.x()-next.x()-next.w()==s.peer(),"anchored ownership row");
            }else require(next.y()==h.y()+h.h()+s.peer(),"group line/actual control spacing");
            proveHeader(h,gui);
        }
        var a=s.rect(SellBoxSettingsLayout.Field.INTERVAL_MODE,offset);
        var b=s.rect(SellBoxSettingsLayout.Field.CLOSE_MODE,offset);
        var modeClip=s.clip(s.lane(SellBoxSettingsLayout.Field.INTERVAL_MODE));
        require(a.h()==b.h()&&a.h()>=gui.controlHeight(),"same full-height measured mode controls");
        if(s.stackedModes())require(a.x()==b.x()&&a.w()==b.w()&&a.w()==modeClip.w()&&b.y()-a.y()-a.h()==s.peer(),"full width stacked equal modes");
        else require(Math.abs(a.w()-b.w())<=1&&b.x()-a.x()-a.w()==s.peer()&&a.x()==modeClip.x()&&b.x()+b.w()==modeClip.x()+modeClip.w(),"full-width peer fill");
    }
    static UiGeometry.Rect actual(SellBoxOwnerForm.Rect r){return new UiGeometry.Rect(r.x(),r.y(),r.w(),r.h());}
    static void proveHeader(SellBoxOwnerForm.Rect r,UiScale gui,SellBoxOwnerForm.Rect... trailing){
        var style=UiSectionHeader.Style.section(gui);
        var controls=java.util.Arrays.stream(trailing).map(SellBoxWorkspaceProof::actual).toList();
        for(String label:new String[]{"Settings","出售规则"}){
            var plan=UiSectionHeader.measureBelow(actual(r),controls,label,gui,style,
                (text,cap)->text.codePointCount(0,text.length())*Math.max(1,cap/2)).orElseThrow();
            var band=UiSectionHeader.physical(actual(r),gui);
            require(plan.rule().x()==band.x()&&plan.rule().w()==band.w()&&plan.rule().bottom()==band.bottom(),"actual library full-width rule");
            require(plan.rule().h()==1&&plan.caption().bottom()+style.markerGapPx()<=plan.rule().y(),"physical hairline/title gap");
            for(var control:controls){
                if(control.y()>=r.y()+r.h()||control.y()+control.h()<=r.y())continue;
                var p=UiSectionHeader.physical(control,gui);
                require(p.bottom()+style.markerGapPx()<=plan.rule().y(),"trailing tab/line clearance");
            }
        }
    }
    public static void main(String[] args){
        int count=0,side=0,stacked=0,scroll=0,fallback=0,stackModes=0,modalCount=0;int[] accepted=new int[3];
        for(int[] size:new int[][]{{1920,1080},{1600,1000},{1280,960},{1280,720},{2560,1440},{1024,768}})
          for(int scale=1;scale<=4;scale++)for(UiDensity density:UiDensity.values())for(double factor:new double[]{.75,1,1.5}){
            int width=size[0]/scale,height=size[1]/scale;
            var secondary=modal(width,height,density,scale,factor);
            if(secondary!=null){
                modalCount++;require(secondary.modal()&&secondary.coordinates().length==0&&secondary.salePane()==null&&secondary.playerPane()==null,"modal has no native slots");
                var r=secondary.root();require(Math.abs(2*r.x()+r.w()-width)<=1&&Math.abs(2*r.y()+r.h()-height)<=1,"modal centered");
                checkSettings(secondary,new UiScale(scale,new UiFontScale(factor)));
            }
            for(boolean cmd:new boolean[]{false,true}){
                var w=layout(width,height,cmd,density,scale,factor);
                if(w==null){fallback++;continue;}
                checkLayout(w,cmd,new UiScale(scale,new UiFontScale(factor)));count++;accepted[factor==.75?0:factor==1?1:2]++;
                if(w.stacked())stacked++;else side++;
                if(w.settings()!=null&&w.settings().maxScroll(0)>0)scroll++;if(w.settings()!=null&&w.settings().stackedModes())stackModes++;
            }
        }
        require(modalCount>0&&side>0&&stacked>0&&scroll>0&&stackModes>0&&accepted[0]>0&&accepted[1]>0&&accepted[2]>0,"responsive font modes");
        require(layout(120,90,false,UiDensity.DEFAULT,4,1)==null,"unsafe tiny view should fall back");
        var wide=layout(800,540,false,UiDensity.DEFAULT,2,1);
        int[] topology=SellBoxHostTopology.small();require(topology.length==67&&topology[3]==27,"host descriptor header");for(int i=0;i<63;i++)require(topology[4+i]==i,"all true sale/player slots map once");
        var switching=fixture();Slot[] same=switching.slots.toArray(Slot[]::new);
        var remount=new SellBoxWorkspaceMount();
        for(double factor:new double[]{.75,1,1.5,1,.75}){
            var plan=layout(800,540,false,UiDensity.DEFAULT,2,factor);
            require(remount.mount(switching,plan)&&remount.matches(switching),"font-scale lease transition");
            for(int i=0;i<63;i++)require(switching.slots.get(i)==same[i],"font change replaced native identity");
            require(remount.restore(switching),"font change did not restore native lease");
            for(int i=0;i<63;i++)require(same[i].x==ox(i)&&same[i].y==oy(i),"font change changed historical native coordinates");
        }
        var malformed=fixture();malformed.slots.set(9,new Slot(7,7));
        var broken=new SellBoxWorkspaceMount();
        require(!broken.mount(malformed,wide)&&!broken.poisoned(),"noncanonical source layout must be refused");
        var altered=fixture();var token=new SellBoxWorkspaceMount();
        require(token.mount(altered,wide),"corruption fixture mount");
        Slot captured=altered.slots.get(5);
        altered.slots.set(5,new Slot(captured.x,captured.y));
        require(!token.matches(altered),"replacement identity erroneously accepted");
        require(!token.restore(altered)&&token.poisoned(),"identity anomaly must close");
        require(captured.x==ox(5)&&captured.y==oy(5),"captured Slot not restored despite failure");
        System.out.println("PASS: "+count+" layouts ("+side+" side, "+stacked+" stacked, "+scroll+" scroll, "+stackModes+" stacked mode controls, "+modalCount+" no-slot centered modals, "+fallback+" safe fallback; font-scale 0.75/1/1.5="+java.util.Arrays.toString(accepted)+"), exact 63-Slot final-field bind/restore; tiny, alien and replaced slots rejected.");
        if(formalPresent())formalMatrix();else System.out.println("SellBox V2 matrix not requested: legacy library has no UiFormColumns ABI.");
    }

    private static boolean formalPresent(){try{Class.forName("dev.sightplane.ui.UiFormColumns");return true;}catch(ClassNotFoundException absent){return false;}}
    private static SellBoxSettingsLayout.CopyBudget formalCopy(int l,int r,int body,int peer,double factor,int scale){
        int mode=measured(100,factor,scale),modeW=Math.max(1,(r-peer)/2-2*peer),checkW=Math.max(1,l-body-peer);boolean stack=(r-peer)/2<mode+2*peer;
        if(stack)modeW=Math.max(1,r-2*peer);
        return new SellBoxSettingsLayout.CopyBudget(stack,lines(mode,modeW),lines(measured(74,factor,scale),r),lines(measured(92,factor,scale),r),
            lines(measured(220,factor,scale),l),lines(measured(195,factor,scale),l),lines(measured(280,factor,scale),r),
            lines(measured(230,factor,scale),r),lines(measured(195,factor,scale),l),lines(measured(130,factor,scale),checkW),
            lines(measured(230,factor,scale),checkW),lines(measured(180,factor,scale),checkW));
    }
    static void formalMatrix(){
        int modal=0,independent=0,wide=0,stacked=0,scroll=0,exact=0,fallback=0;
        for(int[] size:new int[][]{{1920,1080},{1600,1000},{1280,960},{1280,720},{2560,1440},{1024,768},{800,900},{640,800},{600,500}})
            for(int scale=1;scale<=4;scale++)for(UiDensity request:UiDensity.values())for(double factor:new double[]{.75,1,1.5})for(boolean longLabels:new boolean[]{false,true}){
            int w=size[0]/scale,h=size[1]/scale;final int gs=scale;var ui=new UiScale(scale,new UiFontScale(factor));var geo=geometry(ui);
            int[] roles=ui.fontScale().projected(scale);int[][] projected=UiDensity.candidateTokensProjected(scale,true,request,ui.fontScale()),physical=UiDensity.candidateTokens(request,ui.fontScale());
            require(projected.length==physical.length,"density profile order");SellBoxWorkspace.FormalPage page=null;SellBoxWorkspace items=null;
            int[] selected=null;int[] measuredWidth={0,0};
            for(int i=0;i<projected.length;i++){
                int[] p=projected[i];int pad=p[0],gutter=p[1],peer=p[3],section=p[2],margin=p[5],body=roles[1],control=Math.max(13,roles[7]);
                int claim=measured(longLabels?190:45,factor,scale),unit=measured(longLabels?150:52,factor,scale),tab=measured(longLabels?110:68,factor,scale);
                page=SellBoxWorkspace.formal(w,h,pad,gutter,peer,section,margin,p[4],9,body,control,roles[6],claim,unit,tab,physical[i][0],
                    (l,r)->{measuredWidth[0]=l;measuredWidth[1]=r;return formalCopy(l,r,body,peer,factor,gs);},geo);
                if(page==null)continue;
                selected=p;
                // Same authentic native container receipt as the existing item page.
                int band=UiSectionHeader.formalBandForTransform(scale,1,0,ui.fontScale().tokensPx()),
                    top=Math.max(UiSectionHeader.formalBandForTransform(scale,1,control,ui.fontScale().tokensPx()),control+peer+1);
                int[] raw=UiContainerWorkspace.fit(w,h,1,9,3,18,top+2*pad,band+peer,pad,gutter,peer,margin);
                if(raw!=null&&raw.length==24&&raw[0]==1)raw=UiContainerWorkspace.fit(w,h,1,9,3,18,band+control+peer+2*pad,band+peer,pad,gutter,peer,margin);
                if(raw!=null&&raw.length==24){
                    int width=raw[11]-2*pad;var copy=formalCopy(width,width,body,peer,factor,scale);
                    items=SellBoxWorkspace.resolve(raw,w,h,false,pad,gutter,peer,section,margin,9,roles[0],body,control,roles[6],band,peer+1,claim,unit,p[4],tab,copy,geo,page);
                    if(items!=null){
                        var old=SellBoxWorkspace.resolve(raw,w,h,false,pad,gutter,peer,section,margin,9,roles[0],body,control,roles[6],band,peer+1,claim,unit,p[4],tab,copy,geo);
                        if(old!=null){require(items.root().equals(old.root())&&java.util.Arrays.equals(items.coordinates(),old.coordinates()),"formal settings changes native item geometry");exact++;}
                    }
                }
                break;
            }
            if(page==null){fallback++;continue;}
            var m=SellBoxWorkspace.modalFormal(page);modal++;require(m.modal()&&m.coordinates().length==0&&m.salePane()==null&&m.playerPane()==null,"host modal owns no slots");
            var s=page.settings();var box=page.frame();var content=page.content();int pad=selected[0];
            require(Math.abs(2*box.x()+box.w()-w)<=1&&Math.abs(2*box.y()+box.h()-h)<=1,"centered one outer frame");
            require(content.x()-box.x()==pad&&content.y()-box.y()==pad&&box.x()+box.w()-content.x()-content.w()==pad&&box.y()+box.h()-content.y()-content.h()==pad,"single four-side shared inset");
            require(page.band().x()==page.body().x()&&page.band().w()==page.body().w()&&page.body().y()-page.band().y()-page.band().h()==page.afterSection(),"single formal header/body rectangle");
            require(page.itemsTab().w()==page.ownerTab().w()&&page.itemsTab().h()==page.ownerTab().h()&&page.ownerTab().x()-page.itemsTab().x()-page.itemsTab().w()==selected[3],"equal actual trailing buttons");
            require(Math.abs(2*(page.itemsTab().y()-page.band().y())+page.itemsTab().h()-page.rowH())<=1,"native peers center in formal row");
            proveFormalHeader(page.band(),page.rowH(),page.densityPx(),ui,page.itemsTab(),page.ownerTab());
            proveFormalHeader(s.rect(SellBoxSettingsLayout.Field.OWNER_TITLE,new int[]{0,0}),page.nestedRowH(),page.densityPx(),ui);
            require(s.formal()&&s.ownsScroll(0)&&s.rail(0).equals(page.rail())&&page.rail().x()==page.body().x()+page.body().w()&&page.rail().x()+page.rail().w()<=box.x()+box.w(),"one outer rail");
            require(s.clip(0).w()==measuredWidth[0],"left actual measured width");
            if(page.stacked()){
                stacked++;require(s.lanes()==1&&s.clip(0).w()==measuredWidth[1],"actual one column");
                int[] zero={0,0};var access=s.rect(SellBoxSettingsLayout.Field.ACCESS_TITLE,zero);
                var sale=s.rect(SellBoxSettingsLayout.Field.SALE_TITLE,zero);var notify=s.rect(SellBoxSettingsLayout.Field.NOTIFY_TITLE,zero);
                require(access.y()<sale.y()&&sale.y()<notify.y(),"approved stacked business order");
            }else{
                wide++;require(s.lanes()==2&&s.clip(1).w()==measuredWidth[1]&&!s.ownsScroll(1)&&s.rail(1).w()==0,"two measured columns, exactly one scroll owner");
                require(s.clip(1).x()-s.clip(0).x()-s.clip(0).w()==selected[1],"actual one shared gutter");
                require(s.maxScroll(1)==s.maxScroll(0)&&s.scrollLane(1)==0,"one common scroll extent");
            }
            int[] zero={0,0};int after=geo.formalMetrics(new int[0],page.densityPx())[2];
            for(var pair:new SellBoxSettingsLayout.Field[][]{
                    {SellBoxSettingsLayout.Field.OWNER_TITLE,SellBoxSettingsLayout.Field.IDENTITY},
                    {SellBoxSettingsLayout.Field.ACCESS_TITLE,SellBoxSettingsLayout.Field.PRIVACY},
                    {SellBoxSettingsLayout.Field.SALE_TITLE,SellBoxSettingsLayout.Field.MODE_LABEL},
                    {SellBoxSettingsLayout.Field.NOTIFY_TITLE,SellBoxSettingsLayout.Field.ACTION_BAR}}){
                var hd=s.rect(pair[0],zero);var next=s.rect(pair[1],zero);
                int y=next.y();if(pair[0]==SellBoxSettingsLayout.Field.OWNER_TITLE)y=Math.min(y,Math.min(s.rect(SellBoxSettingsLayout.Field.AVATAR,zero).y(),s.rect(SellBoxSettingsLayout.Field.CLAIM,zero).y()));
                require(y==hd.y()+hd.h()+after,"formal heading uses section gap before first domain row");
            }
            int max=s.maxScroll(0);if(max>0)scroll++;
            boolean[] reached=new boolean[SellBoxSettingsLayout.Field.values().length];
            for(int at=0;at<=max;at++){
                int[] offset={at,at};
                for(var field:SellBoxSettingsLayout.Field.values())reached[field.ordinal()]|=s.fullyVisible(field,offset);
            }
            for(boolean yes:reached)require(yes,"all actual owner controls reachable by one scroll");
            if(max>0){var thumb=s.thumb(0,max);require(s.scrollFromThumb(0,thumb.y())==max,"shared scroll end");}
            if(items!=null){
                independent++;var real=fixture();var mount=new SellBoxWorkspaceMount();Slot[] ids=real.slots.toArray(Slot[]::new);int[] coords=items.coordinates();
                require(items.pageRoot(1).equals(page.frame())&&items.settings()==s&&coords.length==126,"same settings receipt for independent/host paths");
                require(mount.mount(real,items)&&mount.matches(real),"native item lease unchanged");
                for(int i=0;i<63;i++)require(ids[i]==real.slots.get(i)&&ids[i].x==coords[2*i]&&ids[i].y==coords[2*i+1],"native slot identity and exact coordinate");
                require(mount.restore(real),"native item restore");
            }
        }
        require(modal>0&&independent>0&&wide>0&&stacked>0&&scroll>0&&exact>0,"formal matrix spans all modes");
        var tiny=new UiScale(4,new UiFontScale(1.5));
        var profile=UiDensity.candidateTokensProjected(4,true,UiDensity.DEFAULT,tiny.fontScale())[0];int[] roles=tiny.fontScale().projected(4);
        require(SellBoxWorkspace.formal(80,60,profile[0],profile[1],profile[3],profile[2],profile[5],profile[4],9,roles[1],Math.max(13,roles[7]),roles[6],70,60,50,24,(l,r)->formalCopy(l,r,roles[1],profile[3],1.5,4),geometry(tiny))==null,"unsafe tiny V2 settings reject");fallback++;
        System.out.println("SellBox Formal V2: "+modal+" host modals, "+independent+" independent workspaces, "+wide+" two-column, "+stacked+" stacked, "+scroll+" shared scroll, "+exact+" byte-identical native item coordinate mappings, "+fallback+" safe no-fit.");
    }

    private static void proveFormalHeader(SellBoxOwnerForm.Rect band,int rowH,int inset,UiScale scale,SellBoxOwnerForm.Rect... controls){
        var density=inset==16?UiDensity.COMPACT:inset==24?UiDensity.DEFAULT:UiDensity.COMFORTABLE;
        var h=actual(band);var row=new UiGeometry.Rect(h.x(),h.y(),h.w(),rowH);
        var style=UiSectionHeader.Style.section(scale);
        UiSectionHeader.TextMeasure fixture=(label,cap)->Math.max(1,label.codePointCount(0,label.length())*cap/2);
        var actual=java.util.Arrays.stream(controls).map(SellBoxWorkspaceProof::actual).toList();
        var plan=(java.util.Optional<?>)call("UiFormalHeader","measure",new Class[]{UiGeometry.Rect.class,UiGeometry.Rect.class,java.util.Collection.class,String.class,UiScale.class,UiSectionHeader.Style.class,UiDensity.class,UiSectionHeader.TextMeasure.class,double.class},
                h,row,actual,"Settings",scale,style,density,fixture,1.0);
        require(plan.isPresent(),"real formal physical caption/control measure feasible");
        try{
            Object p=plan.orElseThrow(),rule=p.getClass().getMethod("rule").invoke(p),ink=p.getClass().getMethod("row").invoke(p);
            int ruleY=(int)rule.getClass().getMethod("y").invoke(rule),inkY=(int)ink.getClass().getMethod("y").invoke(ink),inkH=(int)ink.getClass().getMethod("h").invoke(ink);
            require(ruleY-inkY-inkH==(inset==16?10:inset==24?12:16)&&(int)rule.getClass().getMethod("h").invoke(rule)==1,"exact physical title-divider gap and hairline");
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
}
