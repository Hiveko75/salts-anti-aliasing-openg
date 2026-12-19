package org.betterLostItems.salts_anti_aliasing.mixin.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the FXAA result and the main target trade their colour textures (see ResolvedScene). */
@Mixin(RenderTarget.class)
public interface RenderTargetAccessor {
    @Accessor("colorTexture")
    void saltsAntiAliasing$setColorTexture(GpuTexture texture);

    @Accessor("colorTextureView")
    void saltsAntiAliasing$setColorTextureView(GpuTextureView view);
}
