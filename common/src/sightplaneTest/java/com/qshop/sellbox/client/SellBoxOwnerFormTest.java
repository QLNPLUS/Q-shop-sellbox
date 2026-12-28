package com.qshop.sellbox.client;

import static com.qshop.sellbox.client.SellBoxOwnerForm.Rect;

public final class SellBoxOwnerFormTest {
    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) {
        int runs=0;
        for (int viewHeight : new int[]{195,240,270,320,360,480,960,1080})
            for(int scale=1; scale<=4; scale++)
                for(int name : new int[]{8,36,55,100,300}) for(int unit : new int[]{8,36,99,300}) {
                    int preferred=(viewHeight-166)/2;
                    var f=SellBoxOwnerForm.layout(42,preferred,176,viewHeight,24,Math.max(1,12/scale),
                            Math.max(1,18/scale),Math.max(1,6/scale),name,unit,9);
                    var p=f.panel();
                    require(p.y()>=24 && p.y()+p.h()<=viewHeight,"outside viewport");
                    require(f.privacy().y()+f.privacy().h() + (f.title().x()-p.x()) == p.y()+p.h(),
                            "side and bottom padding differ");
                    require(f.field().x()+f.field().w()+f.peer() == f.unit().x(),"field overlap/gap");
                    require(f.firstMode().w()==f.secondMode().w(),"unequal mode buttons");
                    require(f.firstMode().x()+f.firstMode().w()+f.peer()<=f.secondMode().x(),"mode gap");
                    require(f.identity().x()>=f.avatar().x()+f.avatar().w()+f.peer()
                            && f.identity().x()+f.identity().w()+f.peer()<=f.claim().x(),"owner row overlap");
                    Rect[] ordered={f.title(),f.avatar(),f.modeLabel(),f.firstMode(),f.intervalLabel(),
                            f.field(),f.actionBar(),f.chat(),f.privacy()};
                    int last=p.y();
                    for(Rect r:ordered){
                        require(r.x()>=p.x() && r.x()+r.w()<=p.x()+p.w() && r.w()>0 && r.h()>0
                                && r.y()>=last,"bounds or order");
                        last=r.y()+r.h();
                    }
                    runs++;
                }
        System.out.println("PASS: "+runs+" owner layouts, GUI scales 1–4, localized widths and compact viewports.");
    }
}
