package org.betterLostItems.salts_anti_aliasing.mixin.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import org.betterLostItems.salts_anti_aliasing.client.SaltsAntiAliasingClient;
import org.betterLostItems.salts_anti_aliasing.client.render.common.RenderRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Before the main target destroys its textures (resize, format change by another mod, shutdown) it gets
 * its own colour texture back, so it never destroys the FXAA result in place of its own texture.
 */
@Mixin(RenderTarget.class)
public abstract class RenderTargetMixin {
    @Inject(method = "destroyBuffers", at = @At("HEAD"))
    private void saltsAntiAliasing$giveBackBeforeDestroy(CallbackInfo callbackInfo) {
        RenderRuntime runtime = SaltsAntiAliasingClient.runtimeOrNull();
        if (runtime != null) {
            runtime.beforeTargetDestroyed((RenderTarget) (Object) this);
        }
    }
}
