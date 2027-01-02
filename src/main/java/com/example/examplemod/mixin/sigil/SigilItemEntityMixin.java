package com.example.examplemod.mixin.sigil;

import com.example.examplemod.rootimpact.compat.avatar.GnosisContent;
import com.example.examplemod.rootimpact.sigil.SigilReturnService;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bound sigils survive ordinary item-entity damage and return instead of being destroyed by the void. */
@Mixin(ItemEntity.class)
public abstract class SigilItemEntityMixin {

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void rootimpact$protectSigil(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (!GnosisContent.isBoundSigil(entity.getItem())) return;

        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            // If the return dimension is temporarily unavailable, cancel damage and retry on the next void hit.
            SigilReturnService.returnToPedestal(entity);
            cir.setReturnValue(false);
            return;
        }

        // Explosions, fire, lava, cactus, mobs and other damage must not destroy a sigil.
        cir.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void rootimpact$preventSigilDespawn(CallbackInfo ci) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (GnosisContent.isBoundSigil(entity.getItem())) {
            entity.setNeverDespawn();
        }
    }
}
