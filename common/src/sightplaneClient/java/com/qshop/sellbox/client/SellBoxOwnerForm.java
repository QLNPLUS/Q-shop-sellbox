package com.qshop.sellbox.client;

/**
 * Slot-free settings geometry in GUI units. The same absolute rectangles drive paint, pointer,
 * keyboard, caret and narration; the real inventory on the other page is never repositioned.
 */
public record SellBoxOwnerForm(Rect panel, Rect title, Rect avatar, Rect identity, Rect claim,
        Rect modeLabel, Rect firstMode, Rect secondMode, Rect intervalLabel, Rect field, Rect unit,
        Rect actionBar, Rect chat, Rect privacy, int peer) {
    public record Rect(int x, int y, int w, int h) {}
    private static int clamp(int x, int min, int max) { return Math.min(Math.max(x, min), max); }
    public static SellBoxOwnerForm layout(int x, int preferredY, int width, int viewHeight, int tabHeight,
            int padding, int groupGap, int peers, int localizedClaimWidth, int widestUnitWidth, int lineHeight) {
        int p = clamp(padding, 2, 24), g = clamp(groupGap, 2, 24), q = clamp(peers, 1, 12);
        int control = Math.max(16, lineHeight + 4), row = Math.max(12, lineHeight + 2);
        int heading = Math.max(12,lineHeight), label = Math.max(10,lineHeight);
        int identityHeight = Math.max(20, 2 * lineHeight + 1);
        // Gap compression is a last resort when GUI scale leaves less than the preferred height.
        int fixed = heading + identityHeight + label * 2 + control * 2 + row * 3;
        int available = Math.max(1,viewHeight - tabHeight - 2);
        while (fixed + 2*p + 3*g + 5*q > available && (g > 2 || p > 2 || q > 1)) {
            if (g > 2) g--; else if (p > 2) p--; else q--;
        }
        int h = fixed + 2*p + 3*g + 5*q;
        int top = clamp(preferredY, tabHeight, Math.max(tabHeight, viewHeight - h - 1));
        int left = x + p, w = width - p*2, right = left + w;
        int y = top + p;
        Rect title = new Rect(left, y, w, heading); y += heading + q;
        Rect avatar = new Rect(left, y + (identityHeight-20)/2, 20,20);
        int claimW = clamp(localizedClaimWidth+8, 26, Math.max(26,w/2-12));
        Rect claim = new Rect(right-claimW,y+(identityHeight-control)/2,claimW,control);
        int nameX = left+20+q;
        Rect identity = new Rect(nameX, y, Math.max(1,claim.x()-q-nameX), identityHeight);
        y += identityHeight + g;
        Rect modeLabel = new Rect(left,y,w,label); y += label + q;
        // Peers have exactly matching widths. Put the one rounding pixel into the middle gap.
        int half=(w-q)/2;
        Rect first = new Rect(left,y,half,control), second = new Rect(right-half,y,half,control);
        y += control + g;
        Rect intervalLabel = new Rect(left,y,w,label); y += label + q;
        int unitW = clamp(widestUnitWidth+8,26, Math.max(26,(w-q)/2));
        Rect field = new Rect(left,y,w-unitW-q,control), unit = new Rect(right-unitW,y,unitW,control);
        y += control + g;
        Rect actionBar = new Rect(left,y,w,row); y += row + q;
        Rect chat = new Rect(left,y,w,row); y += row + q;
        Rect privacy = new Rect(left,y,w,row);
        return new SellBoxOwnerForm(new Rect(x,top,width,h),title,avatar,identity,claim,modeLabel,
                first,second,intervalLabel,field,unit,actionBar,chat,privacy,q);
    }
}
