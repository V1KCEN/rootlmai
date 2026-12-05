package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.CombatModifierHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Убирает ванильную прибавку Sharpness из {@code EnchantmentHelper.modifyDamage} для мечей и топоров.
 * <p>
 * Бонус Sharpness уже включён в атрибут ATTACK_DAMAGE предмета (см. {@link CombatModifierHandler}),
 * поэтому в момент удара его нельзя прибавлять второй раз. Остальные эффекты зачарований
 * (Smite, Bane of Arthropods и др.) не затрагиваются.
 */
@Mixin(EnchantmentHelper.class)
public class EnchantmentHelperDamageMixin {

    @Inject(method = "modifyDamage", at = @At("RETURN"), cancellable = true)
    private static void root$removeSharpnessBonus(ServerLevel level, ItemStack tool, Entity entity,
                                                  DamageSource source, float damage,
                                                  CallbackInfoReturnable<Float> cir) {
        if (!CombatModifierHandler.appliesTo(tool)) return;
        double sharpness = CombatModifierHandler.sharpnessBonus(tool);
        if (sharpness <= 0.0D) return;
        cir.setReturnValue(Math.max(damage, cir.getReturnValueF() - (float) sharpness));
    }
}
