package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Запрет бендинга призраков: пассивка воды WaterBoats.tick (влияние на лодки). */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.water.WaterBoats", remap = false)
public abstract class GhostWaterBoatsMixin {

    @Inject(method = "tick(Lnet/minecraft/server/level/ServerPlayer;Lcom/avatarmod/bending/BendingData;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateBoats(ServerPlayer player, @Coerce Object data, CallbackInfo ci) {
        if (AvatarGhostGate.blocks(player)) {
            ci.cancel();
        }
    }
}
