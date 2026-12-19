package org.betterLostItems.salts_anti_aliasing.client.render.common;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.betterLostItems.salts_anti_aliasing.mixin.client.RenderTargetAccessor;

/**
 * The 8-bit picture FXAA writes. After FXAA it stands in for the main picture: the main render target
 * and this one trade their colour textures, so the HUD, the menu blur, screenshots and the copy to the
 * window all use the 8-bit result directly and nothing is copied back. The main target keeps its own
 * depth texture and stays the same object, so code that holds on to the target itself is not affected.
 * <p>
 * The trade is undone before the next world frame is drawn, and before the main target's textures are
 * destroyed (window resize, a mod that changes the main picture's format, shutdown), so the main target
 * always destroys and recreates its own texture.
 */
public final class ResolvedScene {
    private static final String LABEL = "Salt's Anti Aliasing / FXAA result";

    private TextureTarget target;
    /** The main target while it shows the 8-bit result; null while it holds its own colour texture. */
    private RenderTarget shownOn;

    /** The target FXAA draws into, sized like the main target. The main target holds its own texture afterwards. */
    public RenderTarget prepare(RenderTarget main) {
        restore();
        if (target == null) {
            target = new TextureTarget(LABEL, main.width, main.height, GpuFormat.RGBA8_UNORM, null);
        } else if (target.width != main.width || target.height != main.height || target.getColorTexture() == null) {
            target.resize(main.width, main.height);
        }
        return target;
    }

    /** Makes the FXAA result the main picture until {@link #restore()}. */
    public void showOn(RenderTarget main) {
        if (target == null || shownOn != null || main.getColorTexture() == null || target.getColorTexture() == null) {
            return;
        }
        trade(main, target);
        shownOn = main;
    }

    /** Gives the main target its own colour texture back. */
    public void restore() {
        RenderTarget main = shownOn;
        if (main != null) {
            shownOn = null;
            trade(main, target);
        }
    }

    public boolean isShown() {
        return shownOn != null;
    }

    /** Called before any render target destroys its textures. */
    public void beforeDestroy(RenderTarget destroyed) {
        if (destroyed == shownOn) {
            restore();
        }
    }

    public void close() {
        restore();
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
    }

    private static void trade(RenderTarget first, RenderTarget second) {
        RenderTargetAccessor a = (RenderTargetAccessor) first;
        RenderTargetAccessor b = (RenderTargetAccessor) second;
        GpuTexture texture = first.getColorTexture();
        GpuTextureView view = first.getColorTextureView();
        a.saltsAntiAliasing$setColorTexture(second.getColorTexture());
        a.saltsAntiAliasing$setColorTextureView(second.getColorTextureView());
        b.saltsAntiAliasing$setColorTexture(texture);
        b.saltsAntiAliasing$setColorTextureView(view);
    }
}
