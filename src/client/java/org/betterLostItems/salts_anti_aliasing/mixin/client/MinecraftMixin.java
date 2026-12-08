package org.betterLostItems.salts_anti_aliasing.mixin.client;

import net.minecraft.client.Minecraft;
import org.betterLostItems.salts_anti_aliasing.client.SaltsAntiAliasingClient;
import org.betterLostItems.salts_anti_aliasing.client.render.common.RenderRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/** Tries FXAA again after a resource reload (the post chain is loaded anew). */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "reloadResourcePacks()Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"))
    private void saltsAntiAliasing$resetAfterReload(CallbackInfoReturnable<CompletableFuture<Void>> result) {
        Minecraft minecraft = (Minecraft) (Object) this;
        result.getReturnValue().thenRun(() -> minecraft.execute(() -> {
            RenderRuntime runtime = SaltsAntiAliasingClient.runtimeOrNull();
            if (runtime != null) {
                runtime.retryRendering();
            }
        }));
    }
}
