package org.betterLostItems.salts_anti_aliasing.client.render.opengl;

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
import org.betterLostItems.salts_anti_aliasing.client.debug.EdgeDebugAnalyzer;
import org.betterLostItems.salts_anti_aliasing.client.metrics.MetricsDiagnostics;
import org.betterLostItems.salts_anti_aliasing.client.render.common.RenderingHealth;
import org.betterLostItems.salts_anti_aliasing.client.render.common.ScenePostProcessor;
import org.betterLostItems.salts_anti_aliasing.client.render.vulkan.VulkanDynamicUniforms;

import java.util.List;

/**
 * Final scene effects on Minecraft's OpenGL graphics API: FXAA, SMAA, sharpening and the edge debug
 * view, each one of the mod's post effects run through Minecraft's post chain on the main target. It
 * uses no Vulkan controller and no native library, and it has no temporal resolve.
 */
public final class OpenGlScenePostProcessor implements ScenePostProcessor {
    private static final Identifier NIS_SHARPEN_EFFECT = Identifier.parse(SaltsAntiAliasing.MOD_ID + ":nis_sharpen");
    private static final Identifier FXAA_EFFECT = Identifier.parse(SaltsAntiAliasing.MOD_ID + ":fxaa");
    private static final Identifier EDGE_DEBUG_EFFECT = Identifier.parse(SaltsAntiAliasing.MOD_ID + ":edge_debug");
    private static final Identifier SMAA_EFFECT = Identifier.parse(SaltsAntiAliasing.MOD_ID + ":smaa");

    private final CrossFrameResourcePool finalEffectsResourcePool = new CrossFrameResourcePool(3);
    private final EdgeDebugAnalyzer edgeDebugAnalyzer;
    private String lastConfiguration;
    private boolean finalEffectsDisabledAfterFailure;

    public OpenGlScenePostProcessor(EdgeDebugAnalyzer edgeDebugAnalyzer) {
        this.edgeDebugAnalyzer = edgeDebugAnalyzer;
    }

    @Override
    public void retry() {
        finalEffectsDisabledAfterFailure = false;
    }

    @Override
    public void maintain(AntiAliasingConfig config) {
        String signature = config.mode + ":" + config.sharpenStrength + ":" + config.tuning.spatialAa;
        if (!signature.equals(lastConfiguration)) {
            retry();
            lastConfiguration = signature;
        }
        if (config.mode == AntiAliasingMode.OFF && config.sharpenStrength == 0 && !config.debugViewsEnabled) {
            finalEffectsResourcePool.clear();
        }
    }

    @Override
    public boolean isTemporalResolveAvailable() {
        return false;
    }

    @Override
    public void applyTemporalResolve(GameRenderer gameRenderer, AntiAliasingConfig config) {
        // No temporal modes on OpenGL.
    }

    @Override
    public void applyFinalEffects(GameRenderer gameRenderer, AntiAliasingConfig config) {
        try {
            if (finalEffectsDisabledAfterFailure) {
                return;
            }

            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null) {
                return;
            }

            RenderTarget mainTarget = gameRenderer.mainRenderTarget();
            for (Identifier effectId : antiAliasingEffectsFor(config.mode)) {
                processEffect(minecraft, mainTarget, effectId, config);
            }
            if (config.sharpenStrength > 0.0f) {
                processEffect(minecraft, mainTarget, NIS_SHARPEN_EFFECT, config);
            }
            edgeDebugAnalyzer.captureIfNeeded(mainTarget, config);
            if (config.debugViewsEnabled) {
                processEffect(minecraft, mainTarget, EDGE_DEBUG_EFFECT, config);
            }
        } catch (RuntimeException exception) {
            finalEffectsDisabledAfterFailure = true;
            RenderingHealth.failure(config.mode, exception.getMessage());
            finalEffectsResourcePool.clear();
            SaltsAntiAliasing.LOGGER.error("Disabling final scene effects after a rendering failure (OpenGL)", exception);
            MetricsDiagnostics.error("post_processing", "final_effects_disabled", MetricsDiagnostics.fields(
                    "backend", "OpenGL",
                    "mode", config.mode,
                    "sharpenStrength", config.sharpenStrength,
                    "debugViewsEnabled", config.debugViewsEnabled,
                    "targetWidth", gameRenderer.mainRenderTarget().width,
                    "targetHeight", gameRenderer.mainRenderTarget().height
            ), exception);
        } finally {
            finalEffectsResourcePool.endFrame();
        }
    }

    private void processEffect(Minecraft minecraft, RenderTarget mainTarget, Identifier effectId, AntiAliasingConfig config) {
        PostChain postChain = minecraft.getShaderManager().getPostChain(effectId, LevelTargetBundle.MAIN_TARGETS);
        if (postChain == null) {
            MetricsDiagnostics.warnOnce(
                    "post-chain-missing-" + effectId,
                    "post_processing",
                    "post_chain_unavailable",
                    MetricsDiagnostics.fields(
                            "effect", effectId.toString(),
                            "mode", config.mode,
                            "targetWidth", mainTarget.width,
                            "targetHeight", mainTarget.height
                    )
            );
            throw new IllegalStateException("Shader unavailable: " + effectId);
        }

        MetricsDiagnostics.infoOnce(
                "post-chain-active-" + effectId,
                "post_processing",
                "post_chain_activated",
                MetricsDiagnostics.fields(
                        "backend", "OpenGL",
                        "effect", effectId.toString(),
                        "mode", config.mode,
                        "sharpenStrength", config.sharpenStrength
                )
        );

        VulkanDynamicUniforms.updateTuning(postChain, config);
        postChain.process(mainTarget, finalEffectsResourcePool);
        if (effectId.equals(FXAA_EFFECT) || effectId.equals(SMAA_EFFECT)) {
            RenderingHealth.success(config.mode, mainTarget.width, mainTarget.height);
        }
    }

    private static List<Identifier> antiAliasingEffectsFor(AntiAliasingMode mode) {
        return switch (mode) {
            case FXAA -> List.of(FXAA_EFFECT);
            case SMAA, SMAA_NIS_SHARPEN -> List.of(SMAA_EFFECT);
            default -> List.of();
        };
    }
}
