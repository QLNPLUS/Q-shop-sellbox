package com.qshop.sellbox.client;

import com.qshop.sellbox.client.SellBoxOwnerForm.Rect;

/** Adapter of UI Lib's common workspace geometry to SellBox's exact 27+27+9 native slots.
 * No inventory contents or network authority enter this immutable geometry model. */
public record SellBoxWorkspace(boolean stacked, Rect root, Rect header, Rect title, Rect itemsTab,
        Rect ownerTab, Rect salePane, Rect playerPane, Rect saleCaption, Rect playerCaption,
        Rect saleNote, Rect ownerPane, Rect preferencesPane, Rect notificationsHeading,
        Rect privacyHeading, SellBoxOwnerForm form, int[] coordinates) {
    public static final int PITCH=18;
    @Override public int[] coordinates() { return coordinates.clone(); }
    private static Rect rect(int[] a,int i){return new Rect(a[i],a[i+1],a[i+2],a[i+3]);}
    private static Rect shift(Rect r,int dy){return new Rect(r.x(),r.y()+dy,r.w(),r.h());}
    private static int right(Rect r){return r.x()+r.w();}
    private static int bottom(Rect r){return r.y()+r.h();}
    private static boolean valid(Rect r,Rect outer){
        return r.w()>0&&r.h()>0&&r.x()>=outer.x()&&r.y()>=outer.y()&&right(r)<=right(outer)&&bottom(r)<=bottom(outer);
    }
    private static Rect area(int x,int y,int w,int h){return new Rect(x,y,w,h);}
    private static int clamp(int n,int lo,int hi){return Math.min(Math.max(n,lo),hi);}
    public static SellBoxWorkspace resolve(int[] raw,int viewportWidth,int viewportHeight,boolean command,
            int padding,int gutter,int peer,int section,int lineHeight,int claimWidth,int unitWidth) {
        if(raw==null||raw.length!=24||(raw[0]!=0&&raw[0]!=1))return null;
        int p=Math.max(1,padding),gap=Math.max(1,peer),g=Math.max(2,section);
        Rect root=rect(raw,1),header=rect(raw,5),sale=rect(raw,9),player=rect(raw,13);
        Rect view=area(0,0,viewportWidth,viewportHeight);
        if(!valid(root,view)||!valid(header,root)||!valid(sale,root)||!valid(player,root))return null;
        if(sale.w()<162+2*p||player.w()<162+2*p)return null;
        boolean stacked=raw[0]==1;
        int saleX=raw[17],saleY=raw[18],playerX=raw[20],playerY=raw[21],hotX=raw[22],hotY=raw[23];
        // All visible frames/16x16 hit areas must fit wholly inside their declared pane.
        if(!valid(area(saleX-1,saleY-1,162,54),sale)
                ||!valid(area(playerX-1,playerY-1,162,54),player)
                ||!valid(area(hotX-1,hotY-1,162,18),player))return null;
        int h=Math.max(12,lineHeight),labelH=Math.max(10,lineHeight),control=Math.max(16,lineHeight+4),
                row=Math.max(14,lineHeight+3),identityH=Math.max(20,lineHeight*2+1);
        int settingsHeight=0;
        if(!command){
            int coreHeight=h+gap+identityH+g+labelH+gap+control+g+labelH+gap+control;
            int prefsHeight=h+gap+2*row+gap+g+h+gap+row;
            settingsHeight=2*p+(stacked?coreHeight+g+prefsHeight:Math.max(coreHeight,prefsHeight));
            // Compress only whitespace if the actual viewport is constrained; never cut native controls.
            while(bottom(header)+gutter+settingsHeight>viewportHeight
                    && (g>2||gap>1)) {
                if(g>2)g--;else gap--;
                coreHeight=h+gap+identityH+g+labelH+gap+control+g+labelH+gap+control;
                prefsHeight=h+gap+2*row+gap+g+h+gap+row;
                settingsHeight=2*p+(stacked?coreHeight+g+prefsHeight:Math.max(coreHeight,prefsHeight));
            }
        }
        int panelTop=sale.y(); // Common workspace anchor and stable header/tab position.
        int required=Math.max(root.h(),command?root.h():panelTop-root.y()+settingsHeight);
        if(required>viewportHeight-2)return null;
        int dy=(viewportHeight-required)/2-root.y();
        root=area(root.x(),root.y()+dy,root.w(),required);
        header=shift(header,dy);sale=shift(sale,dy);player=shift(player,dy);
        if(!valid(root,view)||!valid(header,root)||!valid(sale,root)||!valid(player,root))return null;
        saleY+=dy;playerY+=dy;hotY+=dy;panelTop+=dy;
        int headX=header.x()+p,headY=header.y()+p,headW=header.w()-2*p,headH=header.h()-2*p;
        Rect title,itemsTab=null,ownerTab=null;
        if(command){
            title=area(headX,headY,headW,headH);
        }else if(stacked){
            int th=control,tw=(headW-gap)/2;
            title=area(headX,headY,headW,headH-th-gap);
            itemsTab=area(headX,bottom(title)+gap,tw,th);
            ownerTab=area(headX+headW-tw,itemsTab.y(),tw,th);
        }else{
            int tw=Math.max(54,(headW-gap)/4);
            title=area(headX,headY,headW-2*tw-2*gap,headH);
            itemsTab=area(headX+headW-2*tw-gap,headY,tw,headH);
            ownerTab=area(headX+headW-tw,headY,tw,headH);
        }
        if(!valid(title,header)||(!command&&(!valid(itemsTab,header)||!valid(ownerTab,header))))return null;
        Rect sc=area(sale.x()+p,sale.y()+p,sale.w()-2*p,saleY-1-gap-(sale.y()+p));
        Rect pc=area(player.x()+p,player.y()+p,player.w()-2*p,playerY-1-gap-(player.y()+p));
        if(!valid(sc,sale)||!valid(pc,player))return null;
        int noteY=saleY-1+54+gap,noteH=bottom(sale)-p-noteY;
        Rect note=noteH>=h?area(sale.x()+p,noteY,sale.w()-2*p,noteH):null;
        int[] xy=new int[126];
        for(int i=0;i<63;i++){
            int first=i<27?0:i<54?27:54,dx=first==0?saleX:first==27?playerX:hotX,
                    sy=first==0?saleY:first==27?playerY:hotY;
            xy[2*i]=dx+(i-first)%9*PITCH-root.x();
            xy[2*i+1]=sy+(i-first)/9*PITCH-root.y();
        }
        for(int i=0;i<63;i++)for(int j=0;j<i;j++)
            if(Math.abs(xy[2*i]-xy[2*j])<18&&Math.abs(xy[2*i+1]-xy[2*j+1])<18)return null;
        Rect owner=null,prefs=null,notification=null,privacy=null;SellBoxOwnerForm form=null;
        if(!command){
            owner=area(sale.x(),panelTop,sale.w(),settingsHeight);
            prefs=stacked?owner:area(player.x(),panelTop,player.w(),settingsHeight);
            int x=owner.x()+p,y=owner.y()+p,w=owner.w()-2*p,rx=x+w;
            Rect ownerTitle=area(x,y,w,h);y+=h+gap;
            Rect avatar=area(x,y+(identityH-20)/2,20,20);
            int cw=clamp(claimWidth+8,26,Math.max(26,w/2-12));
            Rect claim=area(rx-cw,y+(identityH-control)/2,cw,control);
            Rect identity=area(x+20+gap,y,Math.max(1,claim.x()-gap-(x+20+gap)),identityH);
            y+=identityH+g;
            Rect mode=area(x,y,w,labelH);y+=labelH+gap;
            int half=(w-gap)/2;
            Rect first=area(x,y,half,control),second=area(rx-half,y,half,control);y+=control+g;
            Rect interval=area(x,y,w,labelH); y+=labelH+gap;
            int uw=clamp(unitWidth+8,26,Math.max(26,(w-gap)/2));
            Rect field=area(x,y,w-uw-gap,control),unit=area(rx-uw,y,uw,control);y+=control+g;
            if(!stacked){x=prefs.x()+p;y=prefs.y()+p;w=prefs.w()-2*p;}
            notification=area(x,y,w,h);y+=h+gap;
            Rect action=area(x,y,w,row);y+=row+gap;
            Rect chat=area(x,y,w,row);y+=row+g;
            privacy=area(x,y,w,h);y+=h+gap;
            Rect only=area(x,y,w,row);
            if(!valid(owner,root)||!valid(prefs,root)||!valid(only,prefs))return null;
            form=new SellBoxOwnerForm(owner,ownerTitle,avatar,identity,claim,mode,first,second,
                    interval,field,unit,action,chat,only,gap);
        }
        return new SellBoxWorkspace(stacked,root,header,title,itemsTab,ownerTab,sale,player,sc,pc,note,
                owner,prefs,notification,privacy,form,xy);
    }
}
