package org.betterLostItems.salts_anti_aliasing.client.render.common;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.resource.ResourceHandle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import org.betterLostItems.salts_anti_aliasing.SaltsAntiAliasing;
import org.betterLostItems.salts_anti_aliasing.client.config.AntiAliasingConfig;
import org.betterLostItems.salts_anti_aliasing.client.config.AntiAliasingMode;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * FXAA on the finished scene through Minecraft's own post chain. The post chain is part of the game's
 * renderer and runs on OpenGL and on Vulkan alike, so nothing here depends on the graphics API.
 * <p>
 * One pass: FXAA reads the main picture and writes its result, rounded to 8 bits with a small noise, into
 * a target of its own ({@link ResolvedScene}). That result then stands in for the main picture until the
 * next world frame, so there is no copy back and everything drawn afterwards (HUD, menus, blur) is drawn
 * onto the 8-bit result. The main render target stays the same object and keeps its depth.
 */
public final class FxaaPostEffect {
    private static final Identifier FXAA_EFFECT = Identifier.parse(SaltsAntiAliasing.MOD_ID + ":fxaa");
    /** The output target named in fxaa.json; it is handed to the post chain as an external target. */
    private static final Identifier RESULT_TARGET = Identifier.parse(SaltsAntiAliasing.MOD_ID + ":fxaa_result");
    private static final Set<Identifier> CHAIN_TARGETS = Set.of(PostChain.MAIN_TARGET_ID, RESULT_TARGET);

    private final CrossFrameResourcePool resourcePool = new CrossFrameResourcePool(3);
    private final ResolvedScene result = new ResolvedScene();
    private boolean disabledAfterFailure;
    private boolean announced;
    private boolean warnedAboutReplacedEffect;

    public void retry() {
        disabledAfterFailure = false;
        warnedAboutReplacedEffect = false;
    }

    public void releaseResources() {
        result.close();
        resourcePool.clear();
    }

    /** Before the world is drawn: the main target gets its own colour texture back. */
    public void beginFrame() {
        result.restore();
    }

    public void beforeTargetDestroyed(RenderTarget target) {
        result.beforeDestroy(target);
    }

    public void apply(GameRenderer gameRenderer, AntiAliasingConfig config) {
        if (config.mode != AntiAliasingMode.FXAA || disabledAfterFailure) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            // No world: the result picture is not needed until the next one is entered.
            result.close();
            return;
        }
        if (!gameRenderer.gameRenderState().shouldRenderLevel) {
            // A world exists but this frame does not draw it (loading); there is no scene to smooth.
            return;
        }
        RenderTarget mainTarget = gameRenderer.mainRenderTarget();
        try {
            PostChain postChain = minecraft.getShaderManager().getPostChain(FXAA_EFFECT, CHAIN_TARGETS);
            if (postChain == null) {
                throw new IllegalStateException("Shader unavailable: " + FXAA_EFFECT);
            }
            if (!announced) {
                announced = true;
                SaltsAntiAliasing.LOGGER.info("FXAA runs through the game's post chain ({})", RenderRuntime.graphicsApiName());
            }
            FxaaUniforms.update(postChain, config.tuning);
            RenderTarget resultTarget = result.prepare(mainTarget);
            FrameGraphBuilder frame = new FrameGraphBuilder();
            Targets targets = new Targets();
            targets.replace(PostChain.MAIN_TARGET_ID, frame.importExternal("main", mainTarget));
            ResourceHandle<RenderTarget> resultBefore = frame.importExternal("salts_anti_aliasing fxaa result", resultTarget);
            targets.replace(RESULT_TARGET, resultBefore);
            postChain.addToFrame(frame, mainTarget.width, mainTarget.height, targets);
            // A pass that writes a target gives it a new handle. The same handle means the post effect in use
            // does not write the result (a resource pack replaces fxaa.json, for example with the older two-pass
            // file): then the main picture is left as that effect wrote it and nothing is traded.
            boolean wroteResult = targets.get(RESULT_TARGET) != resultBefore;
            frame.execute(resourcePool);
            if (wroteResult) {
                result.showOn(mainTarget);
            } else if (!warnedAboutReplacedEffect) {
                warnedAboutReplacedEffect = true;
                SaltsAntiAliasing.LOGGER.warn("The FXAA post effect in use does not write {} (is fxaa.json replaced by a resource pack?); "
                        + "the main picture stays as that effect leaves it", RESULT_TARGET);
            }
            RenderingHealth.success(AntiAliasingMode.FXAA, mainTarget.width, mainTarget.height);
        } catch (RuntimeException exception) {
            disabledAfterFailure = true;
            RenderingHealth.failure(AntiAliasingMode.FXAA, exception.getMessage());
            result.close();
            resourcePool.clear();
            SaltsAntiAliasing.LOGGER.error("FXAA switched off after a rendering failure ({})", RenderRuntime.graphicsApiName(), exception);
        } finally {
            resourcePool.endFrame();
        }
    }

    /** The two targets the FXAA post chain uses: the main picture (read) and the FXAA result (written). */
    private static final class Targets implements PostChain.TargetBundle {
        private final Map<Identifier, ResourceHandle<RenderTarget>> handles = new HashMap<>();

        @Override
        public void replace(Identifier id, ResourceHandle<RenderTarget> handle) {
            handles.put(id, handle);
        }

        @Override
        public ResourceHandle<RenderTarget> get(Identifier id) {
            return handles.get(id);
        }
    }
}
