package org.betterLostItems.salts_anti_aliasing.client.compat;

import java.lang.reflect.Method;

import net.fabricmc.loader.api.FabricLoader;
import org.betterLostItems.salts_anti_aliasing.SaltsAntiAliasing;

/**
 * Vanilla Finest: whether an Iris shader pack is in use. A shader pack draws the whole scene itself and most
 * packs bring their own anti-aliasing, so Salt's effects would only run a second time on the pack's finished
 * picture. While a pack is in use, the effective mode is Off and sharpening is 0 ({@code RenderRuntime}); the
 * saved settings stay as they are and apply again when the pack is switched off.
 *
 * <p>Asked through Iris' public API ({@code net.irisshaders.iris.api.v0.IrisApi.getInstance().isShaderPackInUse()})
 * by reflection, so Iris stays optional. If Iris is installed but the API cannot be read, a pack is assumed to be in
 * use (Salt stays off rather than running on top of a shader pack). On Vulkan the answer is always no: Iris only
 * runs shader packs on OpenGL ("Iris cannot run when using Vulkan"), so the API is not even asked there.
 */
public final class IrisShaders {
    private static final boolean IRIS_LOADED = FabricLoader.getInstance().isModLoaded("iris");
    private static Object api;
    private static Method inUse;
    private static boolean failed;
    private static boolean logged;

    private IrisShaders() {
    }

    /** True while Iris has a shader pack in use. */
    public static boolean packInUse() {
        if (!IRIS_LOADED
                || !org.betterLostItems.salts_anti_aliasing.client.render.opengl.OpenGlRenderBackend.isOpenGlActive()) {
            return false;
        }
        if (failed) {
            return true;
        }
        try {
            if (inUse == null) {
                Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                api = type.getMethod("getInstance").invoke(null);
                inUse = api.getClass().getMethod("isShaderPackInUse");
            }
            return Boolean.TRUE.equals(inUse.invoke(api));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            if (!logged) {
                logged = true;
                SaltsAntiAliasing.LOGGER.warn("Iris is installed but its shader pack state could not be read; anti-aliasing stays off", e);
            }
            return true;
        }
    }
}
