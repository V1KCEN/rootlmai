package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Запрет бендинга призраков: порыв глайдера ({@code Glider.gust(ServerPlayer)Z}, пакет GliderGust) — способность Airbending
 * вне системы техник ({@code BendingManager.tryStart} её не проходит). Проверено по байткоду avatarmod.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.air.Glider", remap = false)
public abstract class GhostGliderMixin {

    @Inject(method = "gust(Lnet/minecraft/server/level/ServerPlayer;)Z",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateGust(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (AvatarGhostGate.blocks(player)) {
            cir.setReturnValue(false);
        }
    }
}
