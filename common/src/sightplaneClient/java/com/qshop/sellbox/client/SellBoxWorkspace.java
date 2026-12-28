package com.qshop.sellbox.client;

import com.qshop.sellbox.client.SellBoxOwnerForm.Rect;

/** Adapter of UI Lib's common workspace geometry to the exact 27+27+9 native slots.
 * All shapes are measured before mounting; the settings page virtualizes only form rows. */
public record SellBoxWorkspace(boolean stacked, Rect root, Rect header, Rect title, Rect itemsTab,
        Rect ownerTab, Rect salePane, Rect playerPane, Rect saleCaption, Rect playerCaption,
        SellBoxSettingsLayout settings, int[] coordinates) {
    public static final int PITCH=18;
    public static int headerBand(int heading,int lineGap,int hairline){
        return Math.max(12,heading+Math.max(1,lineGap)+Math.max(1,hairline));
    }
    public static int topBand(int heading,int control,int lineGap,int hairline){
        return headerBand(Math.max(heading,control),lineGap,hairline);
    }
    @Override public int[] coordinates() { return coordinates.clone(); }
    public int itemHeight(){return Math.max(bottom(salePane),bottom(playerPane))-root.y();}
    private static Rect rect(int[] a,int i){return new Rect(a[i],a[i+1],a[i+2],a[i+3]);}
    private static Rect shift(Rect r,int dy){return new Rect(r.x(),r.y()+dy,r.w(),r.h());}
    private static int right(Rect r){return r.x()+r.w();}
    private static int bottom(Rect r){return r.y()+r.h();}
    private static boolean valid(Rect r,Rect outer){
        return r.w()>0&&r.h()>0&&r.x()>=outer.x()&&r.y()>=outer.y()&&right(r)<=right(outer)&&bottom(r)<=bottom(outer);
    }
    private static Rect area(int x,int y,int w,int h){return new Rect(x,y,w,h);}
    public static SellBoxWorkspace resolve(int[] raw,int viewportWidth,int viewportHeight,boolean command,
            int padding,int gutter,int peer,int section,int outer,int lineHeight,int headCap,int bodyCap,int controlH,int descLine,
            int headingBand,int reserveBelowControls,int claimWidth,int unitWidth) {
        if(raw==null||raw.length!=24||(raw[0]!=0&&raw[0]!=1))return null;
        int p=Math.max(1,padding),gap=Math.max(1,peer);
        Rect root=rect(raw,1),header=rect(raw,5),sale=rect(raw,9),player=rect(raw,13);
        Rect view=area(0,0,viewportWidth,viewportHeight);
        if(!valid(root,view)||!valid(header,root)||!valid(sale,root)||!valid(player,root))return null;
        if(sale.w()<162+2*p||player.w()<162+2*p)return null;
        boolean stacked=raw[0]==1;
        int saleX=raw[17],saleY=raw[18],playerX=raw[20],playerY=raw[21],hotX=raw[22],hotY=raw[23];
        if(!valid(area(saleX-1,saleY-1,162,54),sale)||!valid(area(playerX-1,playerY-1,162,54),player)
                ||!valid(area(hotX-1,hotY-1,162,18),player))return null;
        var m=SellBoxSettingsLayout.Metrics.of(p,gap,section,lineHeight,headingBand,bodyCap,controlH,descLine);
        int panelTop=sale.y(),beforePanel=panelTop-root.y();
        int settingsHeight=command?0:Math.min(m.naturalHeight(stacked),viewportHeight-2*Math.max(1,outer)-beforePanel);
        // Settings content may scroll, but its viewport must fit a full native control and heading.
        if(!command&&settingsHeight<2*p+Math.max(44,m.identity()+m.heading()+gap))return null;
        int required=Math.max(root.h(),command?root.h():beforePanel+settingsHeight);
        if(required>viewportHeight-2*Math.max(1,outer))return null;
        int dy=(viewportHeight-required)/2-root.y();
        root=area(root.x(),root.y()+dy,root.w(),required);
        header=shift(header,dy);sale=shift(sale,dy);player=shift(player,dy);
        if(!valid(root,view)||!valid(header,root)||!valid(sale,root)||!valid(player,root))return null;
        saleY+=dy;playerY+=dy;hotY+=dy;panelTop+=dy;
        int hx=header.x()+p,hy=header.y()+p,hw=header.w()-2*p,hh=header.h()-2*p;
        Rect title,itemsTab=null,ownerTab=null;
        if(command)title=area(hx,hy,hw,hh);
        else if(stacked){
            int th=m.control(),tw=(hw-gap)/2;
            title=area(hx,hy,hw,hh-th-gap);
            itemsTab=area(hx,bottom(title)+gap,tw,th);ownerTab=area(hx+hw-tw,itemsTab.y(),tw,th);
        }else{
            int tw=Math.max(54,(hw-gap)/4);
            // Full content band under the actual peer tabs. The shared painter
            // reserves those trailing controls and spans the line across the full band.
            title=area(hx,hy,hw,hh);
            int th=m.control();
            itemsTab=area(hx+hw-2*tw-gap,hy,tw,th);ownerTab=area(hx+hw-tw,hy,tw,th);
            if(bottom(itemsTab)+reserveBelowControls>bottom(title))return null;
        }
        if(!valid(title,header)||title.h()<headingBand||(!command&&(!valid(itemsTab,header)||!valid(ownerTab,header))))return null;
        if(!command&&stacked&&bottom(title)+gap!=itemsTab.y())return null;
        Rect sc=area(sale.x()+p,sale.y()+p,sale.w()-2*p,saleY-1-gap-(sale.y()+p));
        Rect pc=area(player.x()+p,player.y()+p,player.w()-2*p,playerY-1-gap-(player.y()+p));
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
        if(!command){
            Rect left=area(sale.x(),panelTop,sale.w(),settingsHeight),
                    second=stacked?left:area(player.x(),panelTop,player.w(),settingsHeight);
            if(!valid(left,root)||!valid(second,root))return null;
            settings=SellBoxSettingsLayout.of(stacked,left,second,m,claimWidth,unitWidth);
        }
        return new SellBoxWorkspace(stacked,root,header,title,itemsTab,ownerTab,sale,player,sc,pc,settings,xy);
    }
}
