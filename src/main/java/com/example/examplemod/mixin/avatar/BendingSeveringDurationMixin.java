package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.BloodSeveringDurationManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds a temporary expiry to Avatar's existing single BendingData.severed flag. */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.blood.BendingSevering$Action", remap = false)
public abstract class BendingSeveringDurationMixin {

    @Inject(method = "sever(Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("HEAD"), remap = false, require = 1)
    private void root$refreshSevering(LivingEntity victim, CallbackInfo ci) {
        if (victim instanceof ServerPlayer target) {
            BloodSeveringDurationManager.refreshExisting(target);
        }
    }

    @Inject(
            method = "sever(Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/avatarmod/bending/BendingData;setSevered(Z)V",
                    shift = At.Shift.BEFORE,
                    remap = false),
            remap = false,
            require = 1
    )
    private void root$recordSevering(LivingEntity victim, CallbackInfo ci) {
        if (victim instanceof ServerPlayer target) {
            BloodSeveringDurationManager.recordNewSevering(target);
        }
    }
}
