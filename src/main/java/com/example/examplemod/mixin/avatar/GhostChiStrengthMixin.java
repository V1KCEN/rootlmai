package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Запрет бендинга призраков: пассивка Chi (ChiStrength.tick — модификаторы силы/защиты/регенерации и лечение 'mending'). */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.ChiStrength", remap = false)
public abstract class GhostChiStrengthMixin {

    @Inject(method = "tick(Lnet/minecraft/server/level/ServerPlayer;Lcom/avatarmod/bending/BendingData;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateChi(ServerPlayer player, @Coerce Object data, CallbackInfo ci) {
        if (AvatarGhostGate.blocks(player)) {
            ci.cancel();
        }
    }
}
