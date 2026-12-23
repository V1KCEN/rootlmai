package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Запрет бендинга призраков: пассивное гашение урона от падения у воздушных бендеров
 * ({@code AirbendingPassives.cushionFall(ServerPlayer,F)Z} вызывается из {@code BendingManager.allowDamage}). Возвращает
 * {@code false} («не погасил») — обычный урон падения Minecraft не меняется.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.air.AirbendingPassives", remap = false)
public abstract class GhostAirbendingPassivesMixin {

    @Inject(method = "cushionFall(Lnet/minecraft/server/level/ServerPlayer;F)Z",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateCushion(ServerPlayer player, float distance, CallbackInfoReturnable<Boolean> cir) {
        if (AvatarGhostGate.blocks(player)) {
            cir.setReturnValue(false);
        }
    }
}
