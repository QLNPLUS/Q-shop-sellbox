package com.qshop.sellbox.client;

/** Primitive rectangle carrier for the optional shared geometry receipts.
 * The old experimental form planner had no production callers and is
 * replaced by UiPanelContent, UiFormViewport and UiAnchor through SellBoxSurface. */
public final class SellBoxOwnerForm {
    private SellBoxOwnerForm(){}
    public record Rect(int x,int y,int w,int h){}
}
