package org.betterLostItems.salts_anti_aliasing.client.render.opengl;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import org.betterLostItems.salts_anti_aliasing.client.render.api.RenderBackend;
import org.betterLostItems.salts_anti_aliasing.client.render.api.RenderBackendType;
import org.betterLostItems.salts_anti_aliasing.client.render.api.RenderCapability;
import org.betterLostItems.salts_anti_aliasing.client.render.api.RenderTargetDescriptor;

import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Minecraft's OpenGL graphics API. Only the modes that run as post effects on the finished scene are
 * offered here (FXAA, SMAA and sharpening): they go through Minecraft's own post chain, which works the
 * same on both graphics APIs and leaves the main render target alone, so mods that draw into it (distant
 * terrain renderers such as Voxy) keep working. Everything that owns the scene target or needs native
 * libraries (MSAA, SSAA, upscalers, TAA, FSR, DLSS) stays with the Vulkan backend.
 */
public final class OpenGlRenderBackend implements RenderBackend {
    private static final Set<RenderCapability> CAPABILITIES = EnumSet.of(
            RenderCapability.POST_PROCESSING,
            RenderCapability.SHARPENING
    );

    private final Map<String, RenderTargetDescriptor> declaredTargets = new LinkedHashMap<>();

    @Override
    public RenderBackendType type() {
        return RenderBackendType.OPENGL;
    }

    @Override
    public boolean isAvailable() {
        return isOpenGlActive();
    }

    /** Reports whether Minecraft is currently running on its OpenGL graphics API. */
    public static boolean isOpenGlActive() {
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device != null && device.getDeviceInfo() != null) {
            return isOpenGlBackend(device.getDeviceInfo().backendName());
        }

        return isOpenGlBackend(RenderSystem.getBackendDescription());
    }

    @Override
    public Set<RenderCapability> capabilities() {
        return EnumSet.copyOf(CAPABILITIES);
    }

    @Override
    public void declareTargets(Collection<RenderTargetDescriptor> targets) {
        declaredTargets.clear();
        for (RenderTargetDescriptor target : targets) {
            declaredTargets.put(target.id(), target);
        }
    }

    @Override
    public List<RenderTargetDescriptor> declaredTargets() {
        return List.copyOf(declaredTargets.values());
    }

    private static boolean isOpenGlBackend(String backendName) {
        return backendName != null && backendName.toLowerCase(Locale.ROOT).contains("opengl");
    }
}
