package org.betterLostItems.salts_anti_aliasing.client.render.common;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import org.betterLostItems.salts_anti_aliasing.SaltsAntiAliasing;
import org.betterLostItems.salts_anti_aliasing.client.config.AntiAliasingConfig;
import org.betterLostItems.salts_anti_aliasing.client.config.AntiAliasingMode;

/**
 * FXAA on the finished scene through Minecraft's own post chain. The post chain is part of the game's
 * renderer and runs on OpenGL and on Vulkan alike, so nothing here depends on the graphics API. The main
 * render target is only read and written back, so mods that draw into it (Voxy) keep working.
 */
public final class FxaaPostEffect {
    private static final Identifier FXAA_EFFECT = Identifier.parse(SaltsAntiAliasing.MOD_ID + ":fxaa");

    private final CrossFrameResourcePool resourcePool = new CrossFrameResourcePool(3);
    private boolean disabledAfterFailure;
    private boolean announced;

    public void retry() {
        disabledAfterFailure = false;
    }

    public void releaseResources() {
        resourcePool.clear();
    }

    public void apply(GameRenderer gameRenderer, AntiAliasingConfig config) {
        if (config.mode != AntiAliasingMode.FXAA || disabledAfterFailure) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        RenderTarget mainTarget = gameRenderer.mainRenderTarget();
        try {
            PostChain postChain = minecraft.getShaderManager().getPostChain(FXAA_EFFECT, LevelTargetBundle.MAIN_TARGETS);
            if (postChain == null) {
                throw new IllegalStateException("Shader unavailable: " + FXAA_EFFECT);
            }
            if (!announced) {
                announced = true;
                SaltsAntiAliasing.LOGGER.info("FXAA runs through the game's post chain ({})", RenderRuntime.graphicsApiName());
            }
            FxaaUniforms.update(postChain, config.tuning);
            postChain.process(mainTarget, resourcePool);
            RenderingHealth.success(AntiAliasingMode.FXAA, mainTarget.width, mainTarget.height);
        } catch (RuntimeException exception) {
            disabledAfterFailure = true;
            RenderingHealth.failure(AntiAliasingMode.FXAA, exception.getMessage());
            resourcePool.clear();
            SaltsAntiAliasing.LOGGER.error("FXAA switched off after a rendering failure ({})", RenderRuntime.graphicsApiName(), exception);
        } finally {
            resourcePool.endFrame();
        }
    }
}
