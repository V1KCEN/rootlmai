package com.example.examplemod.mixin.sigil;

import com.example.examplemod.rootimpact.compat.avatar.GnosisContent;
import com.example.examplemod.rootimpact.sigil.SigilReturnService;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bound sigils survive item damage and never reach the normal despawn age. */
@Mixin(ItemEntity.class)
public abstract class SigilItemEntityMixin {
    @Shadow public int age;

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void rootimpact$protectSigil(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (!GnosisContent.isBoundSigil(entity.getItem())) return;

        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            SigilReturnService.returnToPedestal(entity);
            cir.setReturnValue(false);
            return;
        }

        // Explosions, fire, lava, cactus, mobs and other damage cannot destroy a bound sigil.
        cir.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void rootimpact$preventSigilDespawn(CallbackInfo ci) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (!GnosisContent.isBoundSigil(entity.getItem())) return;

        // Prevent the normal 6000-tick item despawn timer.
        this.age = 0;

        // Some vanilla entity paths discard non-living entities below the world without calling hurt().
        // Intercept the ItemEntity tick before that removal path can run.
        if (!entity.level().isClientSide && entity.getY() < entity.level().getMinBuildHeight() - 64.0D) {
            if (!SigilReturnService.returnToPedestal(entity)) {
                // A missing anchor must never destroy the only copy. Keep it alive just above the void threshold.
                entity.setPos(entity.getX(), entity.level().getMinBuildHeight() + 1.0D, entity.getZ());
                entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
            }
            ci.cancel();
        }
    }
}
