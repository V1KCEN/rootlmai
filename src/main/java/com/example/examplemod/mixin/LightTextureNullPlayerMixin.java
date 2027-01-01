package com.example.examplemod.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * LightTexture.updateLightTexture dereferences Minecraft.player several times.
 * Some client transitions can invoke it after the LocalPlayer has already been cleared.
 * Leave the texture dirty and retry when a player exists again.
 */
@Mixin(LightTexture.class)
public abstract class LightTextureNullPlayerMixin {
    @Inject(method = "updateLightTexture(F)V", at = @At("HEAD"), cancellable = true)
    private void rootimpact$skipUpdateWithoutLocalPlayer(float partialTicks, CallbackInfo ci) {
        if (Minecraft.getInstance().player == null) {
            ci.cancel();
        }
    }
}
