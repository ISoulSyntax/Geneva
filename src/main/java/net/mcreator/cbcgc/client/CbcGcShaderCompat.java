package net.mcreator.cbcgc.client;

import net.neoforged.fml.ModList;
import java.lang.reflect.Method;

/** Optional Iris public API only; no compile/runtime dependency when Iris is absent. */
public final class CbcGcShaderCompat {
    private static boolean initialized,failed;
    private static Object iris;
    private static Method shaderPack,shadowPass,packName;
    private static void initialize() {
        if(initialized) return;
        initialized=true;
        if(!ModList.get().isLoaded("iris")) return;
        try {
            Class<?> api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            iris=api.getMethod("getInstance").invoke(null);
            shaderPack=api.getMethod("isShaderPackInUse");
            shadowPass=api.getMethod("isRenderingShadowPass");
            try { packName=Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName"); }
            catch(ReflectiveOperationException ignored) { /* Older Iris: unnamed profile below. */ }
            org.slf4j.LoggerFactory.getLogger(CbcGcShaderCompat.class).info(
                    "Iris API bridge ready; shader pack active={}",shaderPack.invoke(iris));
        } catch(ReflectiveOperationException | LinkageError exception) { fail(exception); }
    }
    private static void fail(Throwable exception) {
        failed=true;
        org.slf4j.LoggerFactory.getLogger(CbcGcShaderCompat.class).warn(
                        "Cannot query Iris shader state; custom flame refraction is disabled for safety",exception);
    }
    public static boolean shadowPass() {
        initialize();
        if(iris==null || failed) return false;
        try { return (boolean)shadowPass.invoke(iris); }
        catch(ReflectiveOperationException | LinkageError exception) { fail(exception); return false; }
    }
    public static boolean allowHeatRefraction() {
        initialize();
        if(failed) return false;
        return !shadowPass() && !failed;
    }
    public static boolean shaderPackActive() {
        initialize();
        if(failed || iris==null) return false;
        try { return (boolean)shaderPack.invoke(iris); }
        catch(ReflectiveOperationException | LinkageError exception) { fail(exception); return false; }
    }
    public static String profileKey() {
        if(!shaderPackActive()) return "minecraft:no_shaderpack";
        try {
            String name=packName==null ? "unknown" : String.valueOf(packName.invoke(null));
            return "iris:"+name;
        } catch(ReflectiveOperationException | LinkageError exception) { return "iris:unknown"; }
    }
    private CbcGcShaderCompat() { }
}
