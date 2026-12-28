package com.qshop.sellbox.client;

import dev.sightplane.ui.UiContainerWorkspace;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/** Tests the actual common geometry API and QShop's production native slot binder against
 * immutable coordinate-field, as in Minecraft; a CPU fixture, not a game client. */
public final class SellBoxWorkspaceProof {
    private static void require(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    static SellBoxWorkspace layout(int width,int height,boolean command,int p,int q,int gutter,int outer,int scale){
        for(int compact=0;compact<3;compact++){
            int pad=Math.max(1,p-compact*2),gap=Math.max(1,q-compact),
                    paneGap=Math.max(2,gutter-compact*3),margin=Math.max(1,outer-compact);
            int head=Math.max(1,Math.round(20f/scale)),body=Math.max(1,Math.round(15f/scale)),
                    control=Math.max(16,Math.round(36f/scale)),desc=Math.max(1,Math.round(21f/scale));
            int cap=Math.max(12,head+gap),hdr=Math.max(control,head+4)+2*pad;
            int[] raw=UiContainerWorkspace.fit(width,height,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
            if(raw!=null&&raw[0]==1&&!command){
                hdr=Math.max(12,head)+control+gap+2*pad;
                raw=UiContainerWorkspace.fit(width,height,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
            }
            var r=SellBoxWorkspace.resolve(raw,width,height,command,pad,paneGap,gap,Math.max(1,Math.round(18f/scale)),margin,9,head,body,control,desc,36,48);
            if(r!=null)return r;
        }
        return null;
    }
    static int ox(int i){int first=i<27?0:i<54?27:54;return 8+(i-first)%9*18;}
    static int oy(int i){int first=i<27?0:i<54?27:54;return (first==0?18:first==27?84:142)+(i-first)/9*18;}
    static AbstractContainerMenu fixture(){
        var m=new AbstractContainerMenu();for(int i=0;i<63;i++)m.slots.add(new Slot(ox(i),oy(i)));
        return m;
    }
    static void checkLayout(SellBoxWorkspace w,boolean command,boolean expectedStacked){
        require(w!=null,"expected a viable workspace");
        require(w.stacked()==expectedStacked,"orientation");
        require(command==(w.settings()==null),"settings presence");
        if(!command)checkSettings(w);
        int[] cells=w.coordinates();require(cells.length==126,"63 slots");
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
    static void checkSettings(SellBoxWorkspace w){
        var s=w.settings();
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
            require(s.scrollFromThumb(lane,rail.y())==0,"thumb minimum");
            require(s.scrollFromThumb(lane,thumb.y())==s.maxScroll(lane),"thumb end");
        }
        var a=s.rect(SellBoxSettingsLayout.Field.INTERVAL_MODE,offset);
        var b=s.rect(SellBoxSettingsLayout.Field.CLOSE_MODE,offset);
        require(a.w()==b.w()&&a.x()+a.w()<=b.x(),"mode peer width/bounds");
    }
    public static void main(String[] args){
        int count=0;
        for(int[] size:new int[][]{{1920,1080},{1600,1000},{1280,960}}) for(int scale=1;scale<=4;scale++){
            int width=size[0]/scale,height=size[1]/scale;
            int p=Math.max(1,Math.round(12f/scale)),q=Math.max(1,Math.round(6f/scale)),gutter=Math.max(2,Math.round(28f/scale)),outer=Math.max(1,Math.round(20f/scale));
            boolean side=2*(162+2*p)+gutter<=width-2*outer;
            for(boolean cmd:new boolean[]{false,true}){
                var w=layout(width,height,cmd,p,q,gutter,outer,scale);
                checkLayout(w,cmd,!side);count++;
                // A resize should preserve native inventory identity and alter all hit projections through the same binding.
                // This fixture pairs the coordinate lease with the exact real geometry in every GUI case.
            }
        }
        require(layout(120,90,false,2,1,4,2,4)==null,"unsafe tiny view should fall back");
        var wide=layout(800,540,false,6,3,14,8,2);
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
        System.out.println("PASS: "+count+" layouts, exact 63-Slot final-field bind/restore; tiny, alien and replaced slots rejected.");
    }
}
