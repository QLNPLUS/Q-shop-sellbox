package com.qshop.sellbox.client;

import com.qshop.sellbox.client.SellBoxOwnerForm.Rect;
import java.util.EnumMap;
import java.util.Map;

/** Config-style form geometry. Panels are viewports; rows never get their own tinted cards.
 * Every control is laid out once and projected by the lane's scroll offset. */
public final class SellBoxSettingsLayout {
    public enum Field {
        OWNER_TITLE, AVATAR, IDENTITY, CLAIM, AUTH_NOTE,
        ACCESS_TITLE, PRIVACY, ACCESS_NOTE,
        SALE_TITLE, MODE_LABEL, INTERVAL_MODE, CLOSE_MODE, MODE_NOTE,
        INTERVAL_LABEL, INPUT, UNIT, TRIGGER_NOTE,
        NOTIFY_TITLE, ACTION_BAR, CHAT, NOTIFY_NOTE
    }
    public record Cell(Rect rect,int lane){}
    public record Metrics(int pad,int peer,int section,int heading,int label,int control,int row,int identity,int line) {
        public static Metrics of(int p,int q,int g,int fontLine,int headingBand,int bodyCap,int controlHeight,int descriptionLine){
            int label=Math.max(fontLine,bodyCap),control=Math.max(controlHeight,Math.max(16,fontLine+4));
            return new Metrics(Math.max(1,p),Math.max(1,q),Math.max(2,g),Math.max(12,headingBand),
                    label,control,Math.max(14,label+3),Math.max(control,Math.max(20,label*2+1)),
                    Math.max(1,descriptionLine));
        }
        int ownerH(){return heading+peer+identity+pad+line*2;}
        int accessH(){return heading+peer+row+pad+line*2;}
        int sellH(){return heading+peer+label+peer+control+pad+line*3+section+
                label+peer+control+pad+line*2;}
        int notifyH(){return heading+peer+row+peer+row+pad+line*2;}
        public int naturalHeight(boolean stacked){
            int left=ownerH()+section+accessH()+section+notifyH();
            return 2*pad+(stacked?left+section+sellH():Math.max(left,sellH()));
        }
    }
    private final boolean stacked;
    private final Rect[] panel,clip;
    private final int[] max;
    private final Map<Field,Cell> cells = new EnumMap<>(Field.class);
    private final Metrics m;
    private SellBoxSettingsLayout(boolean stacked,Rect left,Rect right,Metrics m,int claimWidth,int unitWidth) {
        this.stacked=stacked;this.m=m;
        panel=stacked?new Rect[]{left}:new Rect[]{left,right};clip=new Rect[panel.length];max=new int[panel.length];
        for(int i=0;i<panel.length;i++){
            Rect p=panel[i];
            // Both horizontal insets are identical even if the scrollbar needs more space.
            int horizontal=Math.max(2,m.pad());
            clip[i]=new Rect(p.x()+horizontal,p.y()+m.pad(),p.w()-2*horizontal,p.h()-2*m.pad());
        }
        Cursor c=new Cursor(0);
        c.row(Field.OWNER_TITLE,m.heading());c.gap(m.peer());
        int x=c.x,y=c.y,w=c.w,rx=x+w;
        int cw=Math.min(Math.max(26,claimWidth+8),Math.max(26,w/2-12));
        c.add(Field.AVATAR,new Rect(x,y+(m.identity()-20)/2,20,20));
        c.add(Field.CLAIM,new Rect(rx-cw,y+(m.identity()-m.control())/2,cw,m.control()));
        c.add(Field.IDENTITY,new Rect(x+20+m.peer(),y,Math.max(1,w-20-cw-2*m.peer()),m.identity()));
        c.gap(m.identity()+m.pad());c.row(Field.AUTH_NOTE,m.line()*2);c.gap(m.section());
        c.row(Field.ACCESS_TITLE,m.heading());c.gap(m.peer());
        c.row(Field.PRIVACY,m.row());c.gap(m.pad());c.row(Field.ACCESS_NOTE,m.line()*2);
        c.gap(m.section());
        if(stacked){sales(c,unitWidth);c.gap(m.section());notifications(c);c.finish();}
        else{notifications(c);c.finish();Cursor b=new Cursor(1);sales(b,unitWidth);b.finish();}
    }
    private void sales(Cursor c,int unitWidth){
        c.row(Field.SALE_TITLE,m.heading());c.gap(m.peer());c.row(Field.MODE_LABEL,m.label());c.gap(m.peer());
        int half=(c.w-m.peer())/2;
        c.add(Field.INTERVAL_MODE,new Rect(c.x,c.y,half,m.control()));
        c.add(Field.CLOSE_MODE,new Rect(c.x+c.w-half,c.y,half,m.control()));
        c.gap(m.control()+m.pad());c.row(Field.MODE_NOTE,m.line()*3);c.gap(m.section());
        c.row(Field.INTERVAL_LABEL,m.label());c.gap(m.peer());
        int unitW=Math.min(Math.max(26,unitWidth+8),Math.max(26,(c.w-m.peer())/2));
        c.add(Field.INPUT,new Rect(c.x,c.y,c.w-unitW-m.peer(),m.control()));
        c.add(Field.UNIT,new Rect(c.x+c.w-unitW,c.y,unitW,m.control()));
        c.gap(m.control()+m.pad());c.row(Field.TRIGGER_NOTE,m.line()*2);
    }
    private void notifications(Cursor c){
        c.row(Field.NOTIFY_TITLE,m.heading());c.gap(m.peer());
        c.row(Field.ACTION_BAR,m.row());c.gap(m.peer());
        c.row(Field.CHAT,m.row());c.gap(m.pad());c.row(Field.NOTIFY_NOTE,m.line()*2);
    }
    private final class Cursor {
        final int lane,x,w;int y;
        Cursor(int lane){this.lane=lane;Rect v=clip[lane];x=v.x();w=v.w();y=v.y();}
        void add(Field f,Rect r){cells.put(f,new Cell(r,lane));}
        void row(Field f,int h){add(f,new Rect(x,y,w,h));gap(h);}
        void gap(int h){y+=h;}
        void finish(){Rect v=clip[lane];max[lane]=Math.max(0,y-v.y()-v.h());}
    }
    public static SellBoxSettingsLayout of(boolean stacked,Rect left,Rect right,Metrics m,int cw,int uw){
        return new SellBoxSettingsLayout(stacked,left,right,m,cw,uw);
    }
    public int lanes(){return panel.length;}
    public int maxScroll(int lane){return max[lane];}
    public Rect panel(int lane){return panel[lane];}
    public Rect clip(int lane){return clip[lane];}
    public int lane(Field f){return cells.get(f).lane();}
    public Rect rect(Field f,int[] scroll){Cell c=cells.get(f);Rect r=c.rect();
        return new Rect(r.x(),r.y()-Math.max(0,Math.min(max[c.lane()],scroll[c.lane()])),r.w(),r.h());}
    public boolean fullyVisible(Field f,int[] scroll){
        Rect v=clip[lane(f)],r=rect(f,scroll);
        return r.w()>0&&r.h()>0&&r.x()>=v.x()&&r.y()>=v.y()&&r.x()+r.w()<=v.x()+v.w()&&r.y()+r.h()<=v.y()+v.h();
    }
    public int peer(){return m.peer();}
    public int bodyLine(){return m.label();}
    public Rect rail(int lane){
        Rect p=panel[lane],v=clip[lane];
        int bw=Math.max(1,Math.min(2,m.pad()-1));
        return new Rect(p.x()+p.w()-1-bw,v.y(),bw,v.h());
    }
    public Rect thumb(int lane,int offset){
        Rect r=rail(lane);int mh=max[lane];
        int h=mh==0?r.h():Math.min(r.h(),Math.max(6,r.h()*r.h()/(r.h()+mh)));
        int y=r.y()+(mh==0?0:(int)Math.round((double)(r.h()-h)*Math.max(0,Math.min(mh,offset))/mh));
        return new Rect(r.x(),y,r.w(),h);
    }
    public int scrollFromThumb(int lane,double top){
        Rect r=rail(lane),t=thumb(lane,0);
        return r.h()==t.h()?0:Math.max(0,Math.min(max[lane],(int)Math.round((top-r.y())*max[lane]/(r.h()-t.h()))));
    }
}
