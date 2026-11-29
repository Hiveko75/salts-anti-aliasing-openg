package org.betterLostItems.salts_anti_aliasing.client.render.common;

import org.betterLostItems.salts_anti_aliasing.client.render.api.RenderBackend;
import org.betterLostItems.salts_anti_aliasing.client.render.api.RenderBackendType;
import org.betterLostItems.salts_anti_aliasing.client.render.api.RenderCapability;
import org.betterLostItems.salts_anti_aliasing.client.render.api.RenderTargetDescriptor;
import org.betterLostItems.salts_anti_aliasing.client.render.opengl.OpenGlRenderBackend;
import org.betterLostItems.salts_anti_aliasing.client.render.vulkan.VulkanRenderBackend;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * The backend for the graphics API Minecraft is running on. The runtime is created before Minecraft has
 * a GPU device, so the choice is made on every call: OpenGL once Minecraft reports it, Vulkan otherwise
 * (also while no device exists yet, as before).
 */
public final class ActiveRenderBackend implements RenderBackend {
    private final VulkanRenderBackend vulkan;
    private final OpenGlRenderBackend openGl;

    public ActiveRenderBackend(VulkanRenderBackend vulkan, OpenGlRenderBackend openGl) {
        this.vulkan = vulkan;
        this.openGl = openGl;
    }

    private RenderBackend current() {
        return openGl.isAvailable() ? openGl : vulkan;
    }

    /** Reports whether Minecraft is running on Vulkan, the backend with every mode. */
    public boolean isVulkanActive() {
        return vulkan.isAvailable();
    }

    @Override
    public RenderBackendType type() {
        return current().type();
    }

    @Override
    public boolean isAvailable() {
        return current().isAvailable();
    }

    @Override
    public Set<RenderCapability> capabilities() {
        return current().capabilities();
    }

    @Override
    public void declareTargets(Collection<RenderTargetDescriptor> targets) {
        current().declareTargets(targets);
    }

    @Override
    public List<RenderTargetDescriptor> declaredTargets() {
        return current().declaredTargets();
    }
}
