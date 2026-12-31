package com.example.examplemod.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Disables only the vanilla Elytra stack, without changing LivingEntity fall-flying state globally. */
@Mixin(ElytraItem.class)
public abstract class DisableVanillaElytraMixin {
    @Inject(method = "canElytraFly", at = @At("HEAD"), cancellable = true)
    private void rootimpact$denyVanillaElytraStart(ItemStack stack, LivingEntity entity,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (stack.is(Items.ELYTRA)) cir.setReturnValue(false);
    }

    @Inject(method = "elytraFlightTick", at = @At("HEAD"), cancellable = true)
    private void rootimpact$denyVanillaElytraContinue(ItemStack stack, LivingEntity entity, int flightTicks,
                                                       CallbackInfoReturnable<Boolean> cir) {
        if (stack.is(Items.ELYTRA)) cir.setReturnValue(false);
    }
}
