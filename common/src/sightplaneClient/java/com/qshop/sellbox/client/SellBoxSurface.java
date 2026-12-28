package com.qshop.sellbox.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Client-only consumer of QShop's optional ShopUi contract. There is no binary linkage to
 * QShop's experimental API or Sightplane; legacy QShop can still run this addon unchanged.
 * One lookup per classloader (never per slot or per frame). Availability/opt-out is queried
 * through QShop, so the whole suite follows exactly the same client preference.
 */
public final class SellBoxSurface {
    public static final int HOVER = 1, SELECTED = 2, DISABLED = 4, FOCUSED = 8;
    private static final String API = "com.qshop.client.presentation.ShopUi";
    private static final Links LINKS = link();
    private static final MethodHandle WORKSPACE = linkWorkspace();
    private static boolean incompatible;
    private SellBoxSurface() {}

    private record Links(MethodHandle enabled, MethodHandle draw, MethodHandle text, MethodHandle color, MethodHandle metric, MethodHandle close) {}

    private static Links link() {
        try {
            Class<?> api = Class.forName(API, false, SellBoxSurface.class.getClassLoader());
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            return new Links(lookup.findStatic(api, "enabled", MethodType.methodType(boolean.class)),
                    lookup.findStatic(api, "draw", MethodType.methodType(boolean.class, GuiGraphics.class,
                            String.class, int.class, int.class, int.class, int.class, int.class)),
                    lookup.findStatic(api, "text", MethodType.methodType(boolean.class, GuiGraphics.class,
                            Component.class, int.class, int.class, int.class, int.class, String.class,
                            boolean.class, int.class)),
                    lookup.findStatic(api, "color", MethodType.methodType(int.class, String.class, int.class)),
                    lookup.findStatic(api, "metric", MethodType.methodType(int.class, String.class, int.class)),
                    lookup.findStatic(api, "closeScreen", MethodType.methodType(void.class)));
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | LinkageError | SecurityException incompatible) {
            LogUtils.getLogger().warn("Optional QShop UI interface unavailable; using native SellBox screens.", incompatible);
            return null;
        }
    }
    private static MethodHandle linkWorkspace() {
        try {
            Class<?> api=Class.forName(API,false,SellBoxSurface.class.getClassLoader());
            Class<?> i=int.class;
            return MethodHandles.publicLookup().findStatic(api,"workspace",
                    MethodType.methodType(int[].class,i,i,i,i,i,i,i,i,i,i,i,i));
        } catch(ReflectiveOperationException|LinkageError|SecurityException absent) {return null;}
    }
    public static SellBoxWorkspace layout(int w,int h,boolean command,int claimWidth,int unitWidth,int lineHeight) {
        if(WORKSPACE==null||!enabled())return null;
        int p=metric("contentPadding",8),gutter=metric("paneGap",12),q=metric("peerGap",4),
                section=metric("sectionGap",8),outer=metric("outerMargin",8);
        try {
            for(int compact=0;compact<3;compact++){
                int pad=Math.max(1,p-compact*2),gap=Math.max(1,q-compact),
                        paneGap=Math.max(2,gutter-compact*3), margin=Math.max(1,outer-compact);
                int cap=Math.max(12,lineHeight+gap),hdr=Math.max(22,lineHeight+4)+2*pad;
                int[] raw=(int[])WORKSPACE.invokeExact(w,h,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
                if(raw!=null&&raw.length==24&&raw[0]==1&&!command){
                    hdr=Math.max(12,lineHeight)+Math.max(16,lineHeight+4)+gap+2*pad;
                    raw=(int[])WORKSPACE.invokeExact(w,h,1,9,3,18,hdr,cap,pad,paneGap,gap,margin);
                }
                var layout=SellBoxWorkspace.resolve(raw,w,h,command,pad,paneGap,gap,section,lineHeight,claimWidth,unitWidth);
                if(layout!=null)return layout;
            }
            return null;
        }catch(Throwable fault){failed(fault);return null;}
    }

    public static boolean panel(GuiGraphics g,SellBoxOwnerForm.Rect r) {
        return draw(g,"panel",r.x(),r.y(),r.w(),r.h(),0);
    }
    public static boolean label(GuiGraphics g,Component value,SellBoxOwnerForm.Rect r,String role) {
        return text(g,value,r.x(),r.y(),r.w(),r.h(),role,false,color(role.equals("description")?"description":"text",-1));
    }
    public static void header(GuiGraphics g,SellBoxWorkspace w,Component title) {
        panel(g,w.header());label(g,title,w.title(),"heading");
    }
    public static void workspaceInventory(GuiGraphics g,AbstractContainerMenu menu,SellBoxWorkspace w,boolean command) {
        panel(g,w.salePane());panel(g,w.playerPane());
        label(g,Component.translatable("qshop_sellbox.workspace.sale"),w.saleCaption(),"heading");
        label(g,Component.translatable("container.inventory"),w.playerCaption(),"heading");
        if(w.saleNote()!=null)label(g,Component.translatable(command?"qshop_sellbox.workspace.command_hint"
                :"qshop_sellbox.workspace.block_hint"),w.saleNote(),"description");
        for(Slot slot:menu.slots)if(slot.isActive())
            draw(g,"slot",w.root().x()+slot.x-1,w.root().y()+slot.y-1,18,18,0);
    }

    private static boolean failed(Throwable cause) {
        // Do not mask VM errors, interruption, assertion errors or renderer defects.
        if (cause instanceof LinkageError) {
            incompatible = true;
            LogUtils.getLogger().warn("Optional QShop UI is incompatible; falling back to native SellBox screens.", cause);
            return false;
        }
        if (cause instanceof RuntimeException runtime) throw runtime;
        if (cause instanceof Error error) throw error;
        throw new IllegalStateException("QShop client UI adapter failed", cause);
    }
    public static boolean enabled() {
        if (LINKS == null || incompatible) return false;
        try { return (boolean) LINKS.enabled().invokeExact(); }
        catch (Throwable t) { return failed(t); }
    }
    public static boolean draw(GuiGraphics g, String role, int x, int y, int w, int h, int state) {
        if (LINKS == null || incompatible || w <= 0 || h <= 0) return false;
        try { return (boolean) LINKS.draw().invokeExact(g, role, x, y, w, h, state); }
        catch (Throwable t) { return failed(t); }
    }
    public static boolean text(GuiGraphics g, Component value, int x, int y, int w, int h,
                               String role, boolean centered, int color) {
        if (LINKS == null || incompatible || w <= 0 || h <= 0) return false;
        try { return (boolean) LINKS.text().invokeExact(g, value, x, y, w, h, role, centered, color); }
        catch (Throwable t) { return failed(t); }
    }
    public static int color(String role, int legacy) {
        if (LINKS == null || incompatible) return legacy;
        try { return (int) LINKS.color().invokeExact(role, legacy); }
        catch (Throwable t) { failed(t); return legacy; }
    }

    public static int metric(String role, int fallback) {
        if (LINKS == null || incompatible) return fallback;
        try { return (int) LINKS.metric().invokeExact(role, fallback); }
        catch (Throwable t) { failed(t); return fallback; }
    }

    public static void closeScreen() {
        if (LINKS == null || incompatible) return;
        try { LINKS.close().invokeExact(); }
        catch (Throwable t) { failed(t); }
    }

    /** Frame and slots are presentation only. The original menu owns all 63 Slot objects. */
    public static boolean inventory(GuiGraphics g, AbstractContainerMenu menu, int x, int y, int w, int h) {
        if (!draw(g, "panel", x, y, w, h, 0)) return false;
        for (Slot slot : menu.slots) {
            if (slot.isActive()) draw(g, "slot", x + slot.x - 1, y + slot.y - 1, 18, 18, 0);
        }
        return true;
    }
}
