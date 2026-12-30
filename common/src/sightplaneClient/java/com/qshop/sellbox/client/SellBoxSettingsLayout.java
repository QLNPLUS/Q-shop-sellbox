package com.qshop.sellbox.client;

import com.qshop.sellbox.client.SellBoxOwnerForm.Rect;
import java.util.EnumMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/** Only SellBox-specific row order/field composition lives here. Framed
 * content, projected row positions and scrollbar ranges/geometry come from
 * Sightplane UI Lib through the host's optional primitive receipts. */
public final class SellBoxSettingsLayout {
    public interface Geometry {
        int[] panel(Rect r,int p,int scroll,int head,int after,int foot,int before);
        int[] rows(Rect r,int offset,int[] heights,int[] gaps);
        int[] peers(Rect row,int count,int gap,int minimum,int preferred,String align);
        int[] fill(Rect row,int count,int gap,int minimum);
        int[] anchor(Rect row,int gap,int[] min,int[] preferred,int[] max,int[] flags,int[] heights);
        int[] thumb(Rect r,int visible,int content,int offset);
        int offset(Rect r,int visible,int content,int current,double coordinate,double grab);
        default int[] formalMetrics(int[] controls,int insetPx){return new int[0];}
        default int[] formalTrailing(Rect band,int rowH,int peer,int[] widths,int[] heights){return new int[0];}
        default int[] formFrame(int screenW,int screenH,int prefL,int prefR,int minL,int minR,int pad,int gutter,int outer,int band,int after,int rail,int natural){return new int[0];}
        default int[] formProbe(Rect body,int gutter,int minL,int minR,int section){return new int[0];}
        default int[] formColumns(Rect body,int gutter,int minL,int minR,int section,int offset,int[] ah,int[] ag,int[] bh,int[] bg){return new int[0];}
    }
    public enum Field {
        OWNER_TITLE, AVATAR, IDENTITY, CLAIM, AUTH_NOTE,
        ACCESS_TITLE, PRIVACY, ACCESS_NOTE, SALE_TITLE, MODE_LABEL, INTERVAL_MODE, CLOSE_MODE, MODE_NOTE,
        INTERVAL_LABEL, INPUT, UNIT, TRIGGER_NOTE, NOTIFY_TITLE, ACTION_BAR, CHAT, NOTIFY_NOTE
    }
    private enum Kind { SINGLE,IDENTITY,MODES,INTERVAL }
    private record Spec(Kind kind,Field f,int h,int gap){}
    public record Cell(int lane,int row){}
    /** Actual measured wrapped-line counts from the same shared font renderer. */
    public record CopyBudget(boolean stackModes,int modeLines,int modeLabelLines,int intervalLabelLines,
           int authLines,int accessLines,int modeNoteLines,int triggerLines,int notifyLines,int privacyLines,int actionLines,int chatLines){}
    public record Metrics(int pad,int peer,int section,int heading,int afterHeading,int label,int bodyCap,int control,int identity,int line,CopyBudget copy) {
        public static Metrics of(int p,int q,int g,int fontLine,int headingBand,int bodyCap,int controlHeight,int descriptionLine,CopyBudget copy){
            int line=Math.max(1,descriptionLine),label=Math.max(bodyCap,line),control=Math.max(controlHeight,fontLine+4);
            return new Metrics(p,q,g,headingBand,q,label,bodyCap,control,
                    Math.max(control,Math.max(20,label*2+1)),line,copy);
        }
        public static Metrics formal(int p,int peer,int section,int fontLine,int headingBand,int afterHeading,int bodyCap,int controlHeight,int descriptionLine,CopyBudget copy){
            Metrics m=of(p,peer,section,fontLine,headingBand,bodyCap,controlHeight,descriptionLine,copy);
            return new Metrics(m.pad,m.peer,m.section,m.heading,afterHeading,m.label,m.bodyCap,m.control,m.identity,m.line,m.copy);
        }
        int controlRows(int n){return Math.max(control,n*line);}
        int modeHeight(){return Math.max(control,copy.modeLines()*line+2*peer);}
        public int naturalHeight(boolean stacked){
            var left=specs(this,0,stacked);int h=sum(left);
            return 2*pad+(stacked?h:Math.max(h,sum(specs(this,1,false))));
        }
        public int maxRowHeight(boolean stacked){
            int h=specs(this,0,stacked).stream().mapToInt(Spec::h).max().orElse(1);
            return stacked?h:Math.max(h,specs(this,1,false).stream().mapToInt(Spec::h).max().orElse(1));
        }
    }
    private final Rect[] panel,clip,rail;
    private final int[] max,total;
    private final List<Spec>[] specs;
    private final int[][] heights,gaps,plans;
    private final int[] cachedOffsets;
    private final Map<Field,Cell> cells=new EnumMap<>(Field.class);
    private final Geometry geometry;
    private final Metrics m;
    private final int claimWidth,unitWidth;
    /** One logical form/scroll owner; columns are unframed viewports only. */
    private record Formal(Rect body,Rect rail,int gutter,int minLeft,int minRight,int densityPx){}
    private final Formal formal;
    @SuppressWarnings("unchecked")
    private SellBoxSettingsLayout(boolean stacked,Rect left,Rect right,Metrics m,int claimWidth,int unitWidth,int hit,Geometry geometry,Formal formal) {
        this.m=m;this.claimWidth=claimWidth;this.unitWidth=unitWidth;this.geometry=geometry;this.formal=formal;
        panel=stacked?new Rect[]{left}:new Rect[]{left,right};int n=panel.length;
        clip=new Rect[n];rail=new Rect[n];max=new int[n];total=new int[n];
        specs=new List[n];heights=new int[n][];gaps=new int[n][];plans=new int[n][];cachedOffsets=new int[n];
        for(int i=0;i<n;i++){
            specs[i]=specs(m,i,stacked);
            heights[i]=specs[i].stream().mapToInt(Spec::h).toArray();gaps[i]=specs[i].stream().mapToInt(Spec::gap).toArray();
        }
        if(formal!=null){
            if(!projectFormal(0,true))throw new IllegalArgumentException("missing shared column receipt");
        }else for(int i=0;i<n;i++){
            int[] p=geometry.panel(panel[i],m.pad(),hit,0,0,0,0);
            if(p==null||p.length!=20)throw new IllegalArgumentException("missing panel receipt");
            clip[i]=rect(p,0);rail[i]=rect(p,16);
            if(clip[i].w()<=0||clip[i].h()<=0||rail[i].w()<=0)throw new IllegalArgumentException("invalid content/rail");
            int[] a=geometry.rows(clip[i],0,heights[i],gaps[i]);
            if(!valid(a,specs[i].size()))throw new IllegalArgumentException("missing row receipt");
            plans[i]=a;total[i]=a[0];max[i]=a[1];cachedOffsets[i]=a[2];
        }
        for(int i=0;i<n;i++){
            for(int j=0;j<specs[i].size();j++){
                Spec row=specs[i].get(j);
                if(row.h()>clip[i].h())throw new IllegalArgumentException("unreachable complete row");
                Cell c=new Cell(i,j);
                switch(row.kind()){
                    case SINGLE -> cells.put(row.f(),c);
                    case IDENTITY -> {cells.put(Field.AVATAR,c);cells.put(Field.IDENTITY,c);cells.put(Field.CLAIM,c);}
                    case MODES -> {cells.put(Field.INTERVAL_MODE,c);cells.put(Field.CLOSE_MODE,c);}
                    case INTERVAL -> {cells.put(Field.INPUT,c);cells.put(Field.UNIT,c);}
                }
            }
        }
        if(cells.size()!=Field.values().length)throw new IllegalArgumentException("missing domain fields");
        for(Field f:Field.values()){
            Rect r=rect(f,new int[n]);
            if(r.w()<=0||r.h()<=0)throw new IllegalArgumentException("native row cannot fit: "+f);
        }
    }
    private static int sum(List<Spec> r){return r.stream().mapToInt(s->s.h()+s.gap()).sum();}
    private static void single(List<Spec> l,Field f,int h,int gap){l.add(new Spec(Kind.SINGLE,f,h,gap));}
    private static List<Spec> specs(Metrics m,int lane,boolean stacked){
        var r=new ArrayList<Spec>();int peer=m.peer(),sec=m.section(),after=m.afterHeading();
        if(lane==0){
            single(r,Field.OWNER_TITLE,m.heading(),0);r.add(new Spec(Kind.IDENTITY,Field.IDENTITY,m.identity(),after));
            single(r,Field.AUTH_NOTE,m.line()*m.copy().authLines(),peer);
            single(r,Field.ACCESS_TITLE,m.heading(),sec);single(r,Field.PRIVACY,m.controlRows(m.copy().privacyLines()),after);
            single(r,Field.ACCESS_NOTE,m.line()*m.copy().accessLines(),peer);
            if(stacked)sales(r,m,sec);
            single(r,Field.NOTIFY_TITLE,m.heading(),sec);single(r,Field.ACTION_BAR,m.controlRows(m.copy().actionLines()),after);
            single(r,Field.CHAT,m.controlRows(m.copy().chatLines()),peer);single(r,Field.NOTIFY_NOTE,m.line()*m.copy().notifyLines(),peer);
        }else sales(r,m,0);
        return r;
    }
    private static void sales(List<Spec> r,Metrics m,int leading){
        int peer=m.peer(),sec=m.section();
        single(r,Field.SALE_TITLE,m.heading(),leading);single(r,Field.MODE_LABEL,m.line()*m.copy().modeLabelLines(),m.afterHeading());
        if(m.copy().stackModes()){
            single(r,Field.INTERVAL_MODE,m.modeHeight(),peer);
            single(r,Field.CLOSE_MODE,m.modeHeight(),peer);
        }else r.add(new Spec(Kind.MODES,Field.INTERVAL_MODE,m.modeHeight(),peer));
        single(r,Field.MODE_NOTE,m.line()*m.copy().modeNoteLines(),peer);
        single(r,Field.INTERVAL_LABEL,m.line()*m.copy().intervalLabelLines(),sec);r.add(new Spec(Kind.INTERVAL,Field.INPUT,m.control(),peer));
        single(r,Field.TRIGGER_NOTE,m.line()*m.copy().triggerLines(),peer);
    }
    static boolean valid(int[] p,int n){return p!=null&&p.length==3+4*n;}
    static Rect rect(int[] a,int i){return new Rect(a[i],a[i+1],a[i+2],a[i+3]);}
    public static SellBoxSettingsLayout of(boolean stacked,Rect left,Rect right,Metrics m,int cw,int uw,int rail,Geometry geometry){
        try{return new SellBoxSettingsLayout(stacked,left,right,m,cw,uw,rail,geometry,null);}
        catch(IllegalArgumentException invalid){return null;}
    }
    /** Library first pass supplies actual column widths; second pass uses
     * these domain-ordered measured row specs, never independent per-pane scroll. */
    public static int[] formalNatural(Rect body,int gutter,int minimumLeft,int minimumRight,boolean stacked,Metrics m,Geometry geometry){
        List<Spec> l=specs(m,0,stacked),r=stacked?List.of():specs(m,1,false);
        int[] lh=l.stream().mapToInt(Spec::h).toArray(),lg=l.stream().mapToInt(Spec::gap).toArray(),
                rh=r.stream().mapToInt(Spec::h).toArray(),rg=r.stream().mapToInt(Spec::gap).toArray();
        int[] plan=geometry.formColumns(body,gutter,minimumLeft,minimumRight,m.section,0,lh,lg,rh,rg);
        return validColumns(plan,lh.length,rh.length,stacked)?plan:new int[0];
    }
    public static SellBoxSettingsLayout ofFormal(Rect body,Rect left,Rect right,Rect rail,boolean stacked,Metrics m,int cw,int uw,
                                                int gutter,int minimumLeft,int minimumRight,int densityPx,Geometry geometry){
        try{return new SellBoxSettingsLayout(stacked,left,right,m,cw,uw,rail.w(),geometry,new Formal(body,rail,gutter,minimumLeft,minimumRight,densityPx));}
        catch(IllegalArgumentException invalid){return null;}
    }
    private static boolean validColumns(int[] a,int left,int right,boolean stacked){
        return a!=null&&a.length==19+4*(left+right)&&a[0]==2&&a[1]==(stacked?1:0)&&a[5]==left&&a[6]==right;
    }
    private boolean projectFormal(int at,boolean initial){
        boolean stacked=panel.length==1;int[] rh=stacked?new int[0]:heights[1],rg=stacked?new int[0]:gaps[1];
        int[] a=geometry.formColumns(formal.body,formal.gutter,formal.minLeft,formal.minRight,m.section,at,heights[0],gaps[0],rh,rg);
        if(!validColumns(a,heights[0].length,rh.length,stacked))return false;
        for(int i=0;i<panel.length;i++){
            Rect view=rect(a,7+4*i);
            if(!view.equals(panel[i])||view.w()<1||view.h()<1)return false;
            if(!initial&&(max[i]!=a[3]||total[i]!=a[2]))return false;
        }
        for(int i=0;i<panel.length;i++){
            clip[i]=rect(a,7+4*i);rail[i]=i==0?formal.rail:new Rect(0,0,0,0);
            total[i]=a[2];max[i]=a[3];cachedOffsets[i]=a[4];
            int n=heights[i].length,start=19+(i==0?0:heights[0].length*4);
            int[] receipt=new int[3+4*n];receipt[0]=total[i];receipt[1]=max[i];receipt[2]=cachedOffsets[i];
            System.arraycopy(a,start,receipt,3,n*4);plans[i]=receipt;
        }
        return true;
    }
    public boolean formal(){return formal!=null;}
    public int physicalInset(){return formal==null?0:formal.densityPx;}
    public Rect formalBody(){return formal==null?null:formal.body;}
    public int scrollLane(int column){return formal==null?column:0;}
    public boolean ownsScroll(int column){return formal==null||column==0;}
    public int lanes(){return panel.length;}
    public int maxScroll(int lane){return max[lane];}
    public Rect panel(int lane){return panel[lane];}
    public Rect clip(int lane){return clip[lane];}
    public int lane(Field f){return cells.get(f).lane();}
    private int[] projected(int lane,int offset){
        int at=Math.max(0,Math.min(max[lane],offset));
        if(formal!=null){if(at!=cachedOffsets[lane]&&!projectFormal(at,false))return null;return plans[lane];}
        if(at!=cachedOffsets[lane]){
            int[] a=geometry.rows(clip[lane],at,heights[lane],gaps[lane]);
            if(valid(a,specs[lane].size())&&a[0]==total[lane]&&a[1]==max[lane]&&a[2]==at){
                plans[lane]=a;cachedOffsets[lane]=at;
            }else return null;
        }
        return plans[lane];
    }
    public Rect rect(Field f,int[] scroll){
        Cell c=cells.get(f);int[] a=projected(c.lane(),scroll[scrollLane(c.lane())]);
        if(a==null)return new Rect(0,0,0,0);
        Rect r=rect(a,3+4*c.row());
        int w=r.w(),h=r.h(),peer=m.peer();
        int cw=Math.max(1,claimWidth+2*peer),uw=Math.max(1,unitWidth+2*peer);
        int[] parts;
        switch(f){
            case AVATAR,IDENTITY,CLAIM -> {
                int[] widths={20,1,cw};
                parts=geometry.anchor(r,peer,widths,widths,new int[]{20,w,cw},new int[]{0,1,0},new int[]{20,2*m.label()+1,m.control()});
                if(parts==null||parts.length!=12)return new Rect(0,0,0,0);
                return rect(parts,f==Field.AVATAR?0:f==Field.IDENTITY?4:8);
            }
            case INTERVAL_MODE,CLOSE_MODE -> {
                if(m.copy().stackModes())return r;
                parts=geometry.fill(r,2,peer,1);
                if(parts==null||parts.length!=8)return new Rect(0,0,0,0);
                return rect(parts,f==Field.INTERVAL_MODE?0:4);
            }
            case INPUT,UNIT -> {
                int[] widths={24,uw};
                parts=geometry.anchor(r,peer,widths,widths,new int[]{w,uw},new int[]{1,0},new int[]{0,0});
                if(parts==null||parts.length!=8)return new Rect(0,0,0,0);
                return rect(parts,f==Field.INPUT?0:4);
            }
            default -> {return r;}
        }
    }
    public Rect[] identityLines(int[] scroll){
        Rect owner=rect(Field.IDENTITY,scroll);
        int[] lines=geometry.rows(owner,0,new int[]{m.label(),m.label()},new int[]{0,1});
        return valid(lines,2)?new Rect[]{rect(lines,3),rect(lines,7)}:new Rect[]{owner,owner};
    }
    public Rect[] checkboxParts(Field f,int[] scroll){
        Rect row=rect(f,scroll);
        int size=Math.max(1,Math.min(m.bodyCap(),row.h()));
        int[] p=geometry.anchor(row,m.peer(),new int[]{size,1},new int[]{size,1},new int[]{size,row.w()},new int[]{0,1},new int[]{size,0});
        return p!=null&&p.length==8?new Rect[]{rect(p,0),rect(p,4)}:new Rect[]{new Rect(0,0,0,0),new Rect(0,0,0,0)};
    }
    public boolean fullyVisible(Field f,int[] scroll){
        Rect v=clip[lane(f)],r=rect(f,scroll);
        return r.w()>0&&r.h()>0&&r.x()>=v.x()&&r.y()>=v.y()&&r.x()+r.w()<=v.x()+v.w()&&r.y()+r.h()<=v.y()+v.h();
    }
    public int peer(){return m.peer();}
    public int bodyCap(){return m.bodyCap();}
    public int lineHeight(){return m.line();}
    public boolean stackedModes(){return m.copy().stackModes();}
    public Rect rail(int lane){return rail[lane];}
    public Rect thumb(int lane,int offset){
        if(!ownsScroll(lane))return new Rect(0,0,0,0);
        int[] a=geometry.thumb(rail[lane],clip[lane].h(),total[lane],offset);
        return a!=null&&a.length==4?rect(a,0):new Rect(0,0,0,0);
    }
    public int scrollFromThumb(int lane,double top){
        return geometry.offset(rail[lane],clip[lane].h(),total[lane],cachedOffsets[lane],top,0);
    }
}
