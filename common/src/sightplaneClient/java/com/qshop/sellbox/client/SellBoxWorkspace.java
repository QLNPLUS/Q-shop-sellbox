package com.qshop.sellbox.client;

import com.qshop.sellbox.client.SellBoxOwnerForm.Rect;

/** Adapter of UI Lib's common workspace geometry to the exact 27+27+9 native slots.
 * All shapes are measured before mounting; the settings page virtualizes only form rows. */
public record SellBoxWorkspace(boolean stacked,boolean modal, Rect root, Rect header, Rect title, Rect itemsTab,
        Rect ownerTab, Rect salePane, Rect playerPane, Rect saleCaption, Rect playerCaption,
        SellBoxSettingsLayout settings, int[] coordinates,FormalPage formalPage) {
    /** One Settings task/frame independent of the native item layout. */
    public record FormalPage(Rect frame,Rect content,Rect band,Rect body,Rect rail,Rect itemsTab,Rect ownerTab,
                             int densityPx,int rowH,int nestedRowH,int afterSection,boolean stacked,SellBoxSettingsLayout settings){}
    @FunctionalInterface public interface CopyMeasure {SellBoxSettingsLayout.CopyBudget measure(int leftWidth,int rightWidth);}
    public Rect pageRoot(int page){return page==1&&formalPage!=null?formalPage.frame:root;}
    public Rect pageTab(int page,int target){return page==1&&formalPage!=null?(target==0?formalPage.itemsTab:formalPage.ownerTab):(target==0?itemsTab:ownerTab);}
    public Rect pageTitle(int page){return page==1&&formalPage!=null?formalPage.band:title;}
    public SellBoxWorkspace withFormal(FormalPage f){return new SellBoxWorkspace(stacked,modal,root,header,title,itemsTab,ownerTab,salePane,playerPane,saleCaption,playerCaption,f.settings,coordinates,f);}
    public static SellBoxWorkspace modalFormal(FormalPage f){
        return new SellBoxWorkspace(f.stacked,true,f.frame,f.band,f.band,f.itemsTab,f.ownerTab,null,null,null,null,f.settings,new int[0],f);
    }
    public static final int PITCH=18;
    @Override public int[] coordinates() { return coordinates.clone(); }
    public int itemHeight(){return modal?root.h():Math.max(bottom(salePane),bottom(playerPane))-root.y();}
    private static Rect rect(int[] a,int i){return new Rect(a[i],a[i+1],a[i+2],a[i+3]);}
    private static Rect shift(Rect r,int dy){return new Rect(r.x(),r.y()+dy,r.w(),r.h());}
    private static int right(Rect r){return r.x()+r.w();}
    private static int bottom(Rect r){return r.y()+r.h();}
    private static boolean valid(Rect r,Rect outer){
        return r.w()>0&&r.h()>0&&r.x()>=outer.x()&&r.y()>=outer.y()&&right(r)<=right(outer)&&bottom(r)<=bottom(outer);
    }
    private static Rect area(int x,int y,int w,int h){return new Rect(x,y,w,h);}
    /** Shared V2 single-frame plan. Wrap each actual column's own text only
     * after its width is committed; second pass uses these actual row heights. */
    public static FormalPage formal(int viewportW,int viewportH,int pad,int gutter,int peer,int section,int outer,int rail,
                                    int fontLine,int bodyCap,int control,int desc,int claimW,int unitW,int tabText,int densityPx,
                                    CopyMeasure copy,SellBoxSettingsLayout.Geometry geometry){
        int[] top=geometry.formalMetrics(new int[]{control,control},densityPx),nested=geometry.formalMetrics(new int[0],densityPx);
        if(top==null||top.length!=3||nested==null||nested.length!=3)return null;
        int min=Math.max(20+claimW+4*peer+bodyCap*2,24+unitW+3*peer),pref=Math.max(162,min);
        int[] f=geometry.formFrame(viewportW,viewportH,pref,pref,min,min,pad,gutter,outer,top[0],top[2],rail,0);
        if(f==null||f.length!=24)return null;
        Rect b=rect(f,12);
        int[] c=geometry.formProbe(b,gutter,min,min,section);
        if(c==null||c.length!=14||c[0]!=2)return null;
        boolean stack=c[1]==1;
        var budget=copy.measure(c[4],c[8]);
        if(budget==null)return null;
        var m=SellBoxSettingsLayout.Metrics.formal(pad,peer,section,fontLine,nested[0],nested[2],bodyCap,control,desc,budget);
        int[] natural=SellBoxSettingsLayout.formalNatural(b,gutter,min,min,stack,m,geometry);
        if(natural.length<19)return null;
        f=geometry.formFrame(viewportW,viewportH,pref,pref,min,min,pad,gutter,outer,top[0],top[2],rail,natural[2]);
        if(f==null||f.length!=24)return null;
        Rect frame=rect(f,0),content=rect(f,4),band=rect(f,8),body=rect(f,12),lane=rect(f,20);
        int[] finalCols=geometry.formProbe(body,gutter,min,min,section);
        if(finalCols==null||finalCols.length!=14||finalCols[1]!=c[1]||finalCols[4]!=c[4]||finalCols[8]!=c[8]||
                body.h()<m.maxRowHeight(stack))return null;
        int tw=Math.max(1,tabText+2*peer);
        int[] tabs=geometry.formalTrailing(band,top[1],peer,new int[]{tw,tw},new int[]{control,control});
        if(tabs==null||tabs.length!=8)return null;
        Rect item=rect(tabs,0),options=rect(tabs,4);
        if(!valid(item,band)||!valid(options,band)||right(item)>options.x())return null;
        var settings=SellBoxSettingsLayout.ofFormal(body,rect(finalCols,2),rect(finalCols,6),lane,stack,m,claimW,unitW,gutter,min,min,densityPx,geometry);
        return settings==null?null:new FormalPage(frame,content,band,body,lane,item,options,densityPx,top[1],nested[1],top[2],stack,settings);
    }
    /** Settings-only responsive business modal over the actual host canvas.
     * This receipt owns no inventory, no fake slots and no native position. */
    public static SellBoxWorkspace modal(int viewportW,int viewportH,int totalW,boolean stacked,int minimumContent,
            int p,int gutter,int gap,int section,int outer,int fontLine,int bodyCap,int control,int desc,
            int band,int topBand,int claimWidth,int unitWidth,int rail,int tabText,
            SellBoxSettingsLayout.CopyBudget copy,SellBoxSettingsLayout.Geometry geometry){
        int headH=(stacked?band+control+gap:topBand)+2*p;
        var m=SellBoxSettingsLayout.Metrics.of(p,gap,section,fontLine,band,bodyCap,control,desc,copy);
        int formH=Math.min(m.naturalHeight(stacked),viewportH-2*outer-headH-gap);
        if(totalW<=2*p||totalW>viewportW-2*outer||formH<2*p+m.maxRowHeight(stacked)+gap)return null;
        int totalH=headH+gap+formH,x=(viewportW-totalW)/2,y=(viewportH-totalH)/2;
        Rect root=area(x,y,totalW,totalH),header=area(x,y,totalW,headH),body=area(x,y+headH+gap,totalW,formH);
        int[] hp=geometry.panel(header,p,0,0,0,stacked?m.control():0,stacked?gap:0);
        if(hp==null||hp.length!=20)return null;
        Rect content=rect(hp,0),title,itemsTab,ownerTab;
        int tw=Math.max(1,tabText+2*gap);
        if(stacked){
            title=rect(hp,8);int[] peers=geometry.fill(rect(hp,12),2,gap,tw);
            if(peers==null||peers.length!=8)return null;
            itemsTab=rect(peers,0);ownerTab=rect(peers,4);
        }else{
            title=content;int[] peers=geometry.peers(area(content.x(),content.y(),content.w(),m.control()),2,gap,tw,tw,"END");
            if(peers==null||peers.length!=8)return null;
            itemsTab=rect(peers,0);ownerTab=rect(peers,4);
            if(bottom(itemsTab)+gap+1>bottom(title))return null;
        }
        Rect left=body,right=body;
        if(!stacked){
            int[] peers=geometry.fill(body,2,gutter,minimumContent+2*p);
            if(peers==null||peers.length!=8)return null;
            left=rect(peers,0);right=rect(peers,4);
        }
        var settings=SellBoxSettingsLayout.of(stacked,left,right,m,claimWidth,unitWidth,rail,geometry);
        if(settings==null||!valid(title,header)||!valid(itemsTab,content)||!valid(ownerTab,content))return null;
        return new SellBoxWorkspace(stacked,true,root,header,title,itemsTab,ownerTab,null,null,null,null,settings,new int[0],null);
    }
    public static SellBoxWorkspace resolve(int[] raw,int viewportWidth,int viewportHeight,boolean command,
            int padding,int gutter,int peer,int section,int outer,int lineHeight,int headCap,int bodyCap,int controlH,int descLine,
            int headingBand,int reserveBelowControls,int claimWidth,int unitWidth,int rail,int tabText,SellBoxSettingsLayout.CopyBudget copy,SellBoxSettingsLayout.Geometry geometry) {
        return resolve(raw,viewportWidth,viewportHeight,command,padding,gutter,peer,section,outer,lineHeight,headCap,bodyCap,controlH,descLine,headingBand,reserveBelowControls,claimWidth,unitWidth,rail,tabText,copy,geometry,null);
    }
    public static SellBoxWorkspace resolve(int[] raw,int viewportWidth,int viewportHeight,boolean command,
            int padding,int gutter,int peer,int section,int outer,int lineHeight,int headCap,int bodyCap,int controlH,int descLine,
            int headingBand,int reserveBelowControls,int claimWidth,int unitWidth,int rail,int tabText,SellBoxSettingsLayout.CopyBudget copy,SellBoxSettingsLayout.Geometry geometry,FormalPage formal) {
        if(raw==null||raw.length!=24||(raw[0]!=0&&raw[0]!=1)||geometry==null||rail<1||rail>padding)return null;
        int p=Math.max(1,padding),gap=Math.max(1,peer);
        Rect root=rect(raw,1),header=rect(raw,5),sale=rect(raw,9),player=rect(raw,13);
        Rect view=area(0,0,viewportWidth,viewportHeight);
        if(!valid(root,view)||!valid(header,root)||!valid(sale,root)||!valid(player,root))return null;
        if(sale.w()<162+2*p||player.w()<162+2*p)return null;
        boolean stacked=raw[0]==1;
        int saleX=raw[17],saleY=raw[18],playerX=raw[20],playerY=raw[21],hotX=raw[22],hotY=raw[23];
        if(!valid(area(saleX-1,saleY-1,162,54),sale)||!valid(area(playerX-1,playerY-1,162,54),player)
                ||!valid(area(hotX-1,hotY-1,162,18),player))return null;
        var m=SellBoxSettingsLayout.Metrics.of(p,gap,section,lineHeight,headingBand,bodyCap,controlH,descLine,copy);
        int panelTop=sale.y(),beforePanel=panelTop-root.y();
        int settingsHeight=command?0:Math.min(m.naturalHeight(stacked),viewportHeight-2*Math.max(1,outer)-beforePanel);
        // Settings content may scroll, but its viewport must fit a full native control and heading.
        if(!command&&settingsHeight<2*p+m.maxRowHeight(stacked)+gap&&formal==null)return null;
        // Keep the previously admitted native item layout origin whenever
        // legacy sizing fits; a formal settings-only receipt never remaps items.
        int required=Math.max(root.h(),command?root.h():beforePanel+Math.max(0,settingsHeight));
        if(required>viewportHeight-2*Math.max(1,outer)){if(formal==null)return null;required=root.h();}
        int dy=(viewportHeight-required)/2-root.y();
        root=area(root.x(),root.y()+dy,root.w(),required);
        header=shift(header,dy);sale=shift(sale,dy);player=shift(player,dy);
        if(!valid(root,view)||!valid(header,root)||!valid(sale,root)||!valid(player,root))return null;
        saleY+=dy;playerY+=dy;hotY+=dy;panelTop+=dy;
        int[] hp=geometry.panel(header,p,0,0,0,!command&&stacked?m.control():0,!command&&stacked?gap:0);
        if(hp==null||hp.length!=20)return null;
        Rect content=rect(hp,0);
        int hx=content.x(),hy=content.y(),hw=content.w(),hh=content.h();
        Rect title,itemsTab=null,ownerTab=null;
        if(command)title=content;
        else if(stacked){
            Rect body=rect(hp,8),footer=rect(hp,12);
            title=body;
            int[] peers=geometry.fill(footer,2,gap,Math.max(1,tabText+2*gap));
            if(peers==null||peers.length!=8)return null;
            itemsTab=rect(peers,0);ownerTab=rect(peers,4);
        }else{
            int tw=Math.max(1,tabText+2*gap);
            title=content;
            int th=m.control();
            int[] peers=geometry.peers(area(hx,hy,hw,th),2,gap,tw,tw,"END");
            if(peers==null||peers.length!=8)return null;
            itemsTab=rect(peers,0);ownerTab=rect(peers,4);
            if(bottom(itemsTab)+reserveBelowControls>bottom(title))return null;
        }
        if(!valid(title,header)||title.h()<headingBand||(!command&&(!valid(itemsTab,content)||!valid(ownerTab,content))))return null;
        if(!command&&stacked&&bottom(title)+gap!=itemsTab.y())return null;
        int[] sp=geometry.panel(sale,p,0,saleY-1-gap-sale.y()-p,gap,0,0),
              pp=geometry.panel(player,p,0,playerY-1-gap-player.y()-p,gap,0,0);
        if(sp==null||sp.length!=20||pp==null||pp.length!=20)return null;
        Rect sc=rect(sp,4),pc=rect(pp,4),stockContent=rect(sp,0),playerContent=rect(pp,0);
        if(!valid(area(saleX-1,saleY-1,162,54),stockContent)||
           !valid(area(playerX-1,playerY-1,162,54),playerContent)||
           !valid(area(hotX-1,hotY-1,162,18),playerContent))return null;
        if(!valid(sc,sale)||!valid(pc,player)||sc.h()<headingBand||pc.h()<headingBand)return null;
        // Shared content rectangle: caption/line and the true 18-unit slot frame
        // use the same left/right boundaries and exactly one peer gap vertically.
        if(sc.x()!=saleX-1||pc.x()!=playerX-1||sc.w()!=162||pc.w()!=162
                ||bottom(sc)+gap!=saleY-1||bottom(pc)+gap!=playerY-1)return null;
        int[] xy=new int[126];
        for(int i=0;i<63;i++){
            int first=i<27?0:i<54?27:54,dx=first==0?saleX:first==27?playerX:hotX,sy=first==0?saleY:first==27?playerY:hotY;
            xy[2*i]=dx+(i-first)%9*PITCH-root.x();xy[2*i+1]=sy+(i-first)/9*PITCH-root.y();
        }
        for(int i=0;i<63;i++)for(int j=0;j<i;j++)
            if(Math.abs(xy[2*i]-xy[2*j])<18&&Math.abs(xy[2*i+1]-xy[2*j+1])<18)return null;
        SellBoxSettingsLayout settings=null;
        if(!command&&formal!=null)settings=formal.settings;
        else if(!command){
            Rect left=area(sale.x(),panelTop,sale.w(),settingsHeight),
                    second=stacked?left:area(player.x(),panelTop,player.w(),settingsHeight);
            if(!valid(left,root)||!valid(second,root))return null;
            settings=SellBoxSettingsLayout.of(stacked,left,second,m,claimWidth,unitWidth,rail,geometry);
            if(settings==null)return null;
        }
        return new SellBoxWorkspace(stacked,false,root,header,title,itemsTab,ownerTab,sale,player,sc,pc,settings,xy,formal);
    }
}
