package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Запрет бендинга призраков: пассивный полив водным бендером ({@code Watering.canWater(Player)Z}). */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.water.Watering", remap = false)
public abstract class GhostWateringMixin {

    @Inject(method = "canWater(Lnet/minecraft/world/entity/player/Player;)Z",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateWatering(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof ServerPlayer sp && AvatarGhostGate.blocks(sp)) {
            cir.setReturnValue(false);
        }
    }
}
