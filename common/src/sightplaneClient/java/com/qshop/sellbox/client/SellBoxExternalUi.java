package com.qshop.sellbox.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Optional client-only host API. Failure to bind the complete matching modal ABI
 * leaves the existing independent themed/native screens fully functional. */
public final class SellBoxExternalUi {
    private record Api(MethodHandle register,MethodHandle registerModal,MethodHandle requestItems,MethodHandle originalFor,
                       MethodHandle retention,MethodHandle presentationSwitch,MethodHandle settingsOpen,MethodHandle activeModal,
                       MethodHandle push,MethodHandle pop){}
    private static final System.Logger LOG=System.getLogger("qshop_sellbox.host");
    private static final Api API=bind();
    private static boolean registered;
    private static boolean failed;
    private SellBoxExternalUi(){}
    private static Api bind(){
        try{
            Class<?> c=Class.forName("dev.coverstep.ExternalContainerUi",false,SellBoxExternalUi.class.getClassLoader());
            var l=MethodHandles.publicLookup();
            if((int)l.findStatic(c,"abiVersion",MethodType.methodType(int.class)).invokeExact()!=2)return null; // ABI1 rechecked stock coordinates after projection; never opt into it.
            return new Api(l.findStatic(c,"register",MethodType.methodType(boolean.class,Class.class,Class.class,Function.class,Consumer.class,Consumer.class)),
                    l.findStatic(c,"registerModal",MethodType.methodType(boolean.class,Class.class,Function.class,Consumer.class,Function.class)),
                    l.findStatic(c,"requestItems",MethodType.methodType(boolean.class,Object.class)),
                    l.findStatic(c,"originalFor",MethodType.methodType(Object.class,Object.class)),
                    l.findStatic(c,"registerRetention",MethodType.methodType(boolean.class,Class.class,Predicate.class)),
                    l.findStatic(c,"presentationSwitch",MethodType.methodType(boolean.class,Object.class)),
                    l.findStatic(c,"isSettingsOpen",MethodType.methodType(boolean.class,Object.class)),
                    l.findStatic(c,"activeModalScreen",MethodType.methodType(Object.class,Object.class)),
                    l.findStatic(c,"pushModalChild",MethodType.methodType(boolean.class,Object.class,Object.class)),
                    l.findStatic(c,"popModalChild",MethodType.methodType(boolean.class,Object.class,Object.class)));
        }catch(ClassNotFoundException|NoSuchMethodException|IllegalAccessException|LinkageError unavailable){return null;}
        catch(Throwable e){if(e instanceof Error fatal)throw fatal;return null;}
    }
    private static boolean live(){return API!=null&&registered&&!failed;}
    public static boolean available(){return live();}
    private static boolean fault(Throwable e){
        if(e instanceof Error fatal&&!(fatal instanceof LinkageError))throw fatal;
        if(!failed){failed=true;LOG.log(System.Logger.Level.WARNING,"Optional Sightplane host adapter unavailable; keeping independent UI.",e);}
        return false;
    }
    private static boolean registerOne(Class<?> screen,Class<?> menu,Function<Object,int[]> describe,
              Consumer<Object> settings,Consumer<Object> beforeClose,
              Function<Object,Boolean> begin,Consumer<Object> end,Function<Object,String[]> labels,Predicate<Object> retain){
        try{
            if(!(boolean)API.register.invokeExact(screen,menu,describe,settings,beforeClose))return false;
            if(settings!=null&&!(boolean)API.registerModal.invokeExact(screen,begin,end,labels))return false;
            return (boolean)API.retention.invokeExact(screen,retain);
        }catch(Throwable e){return fault(e);}
    }
    public static void register(){
        if(API==null||registered||failed)return;
        boolean block=registerOne(com.qshop.sellbox.SellBoxScreen.class,com.qshop.sellbox.SellBoxMenu.class,
                o->((com.qshop.sellbox.SellBoxScreen)o).hostItemsDescriptor(),
                o->((com.qshop.sellbox.SellBoxScreen)o).beginHostModal(),
                o->((com.qshop.sellbox.SellBoxScreen)o).beforeHostRealClose(),
                o->((com.qshop.sellbox.SellBoxScreen)o).beginHostModal(),
                o->((com.qshop.sellbox.SellBoxScreen)o).endHostModal(),
                o->new String[0],o->((com.qshop.sellbox.SellBoxScreen)o).hostRetainsItems());
        boolean command=registerOne(com.qshop.sellbox.SellBoxCommandScreen.class,com.qshop.sellbox.SellBoxCommandMenu.class,
                o->((com.qshop.sellbox.SellBoxCommandScreen)o).hostItemsDescriptor(),
                null,null,null,null,o->new String[0],o->((com.qshop.sellbox.SellBoxCommandScreen)o).hostRetainsItems());
        registered=block&&command;
    }
    public static Object originalFor(Object current){
        if(!live())return current;
        try{return (Object)API.originalFor.invokeExact(current);}catch(Throwable e){fault(e);return current;}
    }
    public static boolean requestItems(Object original){
        if(!live())return false;
        try{return (boolean)API.requestItems.invokeExact(original);}catch(Throwable e){return fault(e);}
    }
    public static boolean presentationSwitch(Object original){
        if(!live())return false;
        try{return (boolean)API.presentationSwitch.invokeExact(original);}catch(Throwable e){return fault(e);}
    }
    public static boolean settingsOpen(Object original){
        if(!live())return false;
        try{return (boolean)API.settingsOpen.invokeExact(original);}catch(Throwable e){return fault(e);}
    }
    public static Object activeModal(Object original){
        if(!live())return null;
        try{return (Object)API.activeModal.invokeExact(original);}catch(Throwable e){fault(e);return null;}
    }
    public static boolean pushModalChild(Object original,Object child){
        if(!live())return false;
        try{return (boolean)API.push.invokeExact(original,child);}catch(Throwable e){return fault(e);}
    }
    public static boolean popModalChild(Object original,Object child){
        if(!live())return false;
        try{return (boolean)API.pop.invokeExact(original,child);}catch(Throwable e){return fault(e);}
    }
}
