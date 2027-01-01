package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarMovementRestriction;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks only Avatar's explicit MOVEMENT category; utility and combat categories are untouched. */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.BendingManager", remap = false)
public abstract class WeightMovementMixin {

    @Inject(
            method = "tryStart(Lnet/minecraft/server/level/ServerPlayer;Lcom/avatarmod/bending/BendingData;Lcom/avatarmod/bending/BendingRuntime;Lcom/avatarmod/bending/technique/Technique;I)Lcom/avatarmod/bending/technique/BendingAction;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 1
    )
    private static void root$blockMovement(
            ServerPlayer player,
            @Coerce Object data,
            @Coerce Object runtime,
            @Coerce Object technique,
            int slot,
            CallbackInfoReturnable<Object> cir
    ) {
        if (AvatarMovementRestriction.blocksActivation(player, technique)) {
            cir.setReturnValue(null);
        }
    }
}
