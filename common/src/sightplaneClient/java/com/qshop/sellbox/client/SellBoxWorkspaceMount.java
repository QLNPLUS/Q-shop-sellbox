package com.qshop.sellbox.client;

import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Owns one menu's native slot-coordinate lease. Uses QShop's transactional helper
 * rather than a second implementation of the Slot field setter. This is a client-only
 * optional interface. Server classes never link against this class.
 */
public final class SellBoxWorkspaceMount {
    private static final Links LINKS=probe();
    private Object lease;
    private boolean poisoned;
    private record Links(MethodHandle capture,MethodHandle apply,MethodHandle matches,MethodHandle restore){}
    private static Links probe(){
        try{
            Class<?> c=Class.forName("com.qshop.client.presentation.ShopNativeSlots",false,
                    SellBoxWorkspaceMount.class.getClassLoader());
            var l=MethodHandles.publicLookup();
            return new Links(l.findStatic(c,"capture",MethodType.methodType(Object.class,List.class)),
                    l.findStatic(c,"apply",MethodType.methodType(boolean.class,Object.class,List.class,int[].class)),
                    l.findStatic(c,"matches",MethodType.methodType(boolean.class,Object.class,List.class)),
                    l.findStatic(c,"restore",MethodType.methodType(boolean.class,Object.class,List.class)));
        }catch(ClassNotFoundException absent){return null;}
        catch(ReflectiveOperationException|LinkageError|SecurityException absent){
            LogUtils.getLogger().warn("Optional SellBox native layout bridge unavailable.",absent);return null;
        }
    }
    public boolean poisoned(){return poisoned;}
    public boolean hasLease(){return lease!=null;}
    public boolean mount(AbstractContainerMenu menu,SellBoxWorkspace layout){
        if(lease!=null||poisoned||LINKS==null||layout==null||menu.slots.size()!=63)return false;
        // Known slots only. If another mod has changed the structure or original geometry, the old screen owns it.
        for(int i=0;i<63;i++){
            var slot=menu.slots.get(i);
            int first=i<27?0:i<54?27:54,sy=first==0?18:first==27?84:142;
            if(slot.x!=8+(i-first)%9*18||slot.y!=sy+(i-first)/9*18)return false;
        }
        List<?> slots=menu.slots;
        try{
            lease=(Object)LINKS.capture().invokeExact(slots);
            if(lease==null)return false;
            if((boolean)LINKS.apply().invokeExact(lease,slots,layout.coordinates()))return true;
            restore(menu);return false;
        }catch(LinkageError|RuntimeException fault){
            LogUtils.getLogger().warn("SellBox layout refused; restoring original slots.",fault);
            restore(menu);return false;
        }catch(Error fatal){throw fatal;}
        catch(Throwable fault){restore(menu);return false;}
    }
    public boolean matches(AbstractContainerMenu menu){
        if(poisoned||lease==null||LINKS==null)return false;
        List<?> slots=menu.slots;
        try{return (boolean)LINKS.matches().invokeExact(lease,slots);}
        catch(LinkageError|RuntimeException fault){return false;}
        catch(Error fatal){throw fatal;}catch(Throwable fault){return false;}
    }
    public boolean restore(AbstractContainerMenu menu){
        if(lease==null)return !poisoned;
        List<?> slots=menu.slots;
        try{
            if((boolean)LINKS.restore().invokeExact(lease,slots)){lease=null;return true;}
        }catch(LinkageError|RuntimeException fault){
            LogUtils.getLogger().warn("SellBox layout could not safely restore native coordinates.",fault);
        }catch(Error fatal){throw fatal;}catch(Throwable fault){
            LogUtils.getLogger().warn("SellBox native slot restoration failed.",fault);
        }
        poisoned=true;return false;
    }
}
