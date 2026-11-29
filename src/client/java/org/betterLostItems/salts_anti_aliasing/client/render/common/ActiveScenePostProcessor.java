package org.betterLostItems.salts_anti_aliasing.client.render.common;

import net.minecraft.client.renderer.GameRenderer;
import org.betterLostItems.salts_anti_aliasing.client.config.AntiAliasingConfig;
import org.betterLostItems.salts_anti_aliasing.client.render.opengl.OpenGlRenderBackend;

/** Sends scene post-processing to the processor of the graphics API Minecraft is running on. */
public final class ActiveScenePostProcessor implements ScenePostProcessor {
    private final ScenePostProcessor vulkan;
    private final ScenePostProcessor openGl;

    public ActiveScenePostProcessor(ScenePostProcessor vulkan, ScenePostProcessor openGl) {
        this.vulkan = vulkan;
        this.openGl = openGl;
    }

    private ScenePostProcessor current() {
        return OpenGlRenderBackend.isOpenGlActive() ? openGl : vulkan;
    }

    @Override
    public void retry() {
        current().retry();
    }

    @Override
    public void maintain(AntiAliasingConfig config) {
        current().maintain(config);
    }

    @Override
    public boolean isTemporalResolveAvailable() {
        return current().isTemporalResolveAvailable();
    }

    @Override
    public void applyTemporalResolve(GameRenderer gameRenderer, AntiAliasingConfig config) {
        current().applyTemporalResolve(gameRenderer, config);
    }

    @Override
    public void applyFinalEffects(GameRenderer gameRenderer, AntiAliasingConfig config) {
        current().applyFinalEffects(gameRenderer, config);
    }
}
