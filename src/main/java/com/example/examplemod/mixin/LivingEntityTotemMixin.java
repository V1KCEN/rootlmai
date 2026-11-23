package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.tagri.TotemUsesComponent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Миксин для реализации многоразового тотема бессмертия.
 * <p>
 * Перехватывает вызов {@link LivingEntity#checkTotemDeathProtection(DamageSource)}
 * и проверяет, есть ли у тотема компонент {@link TotemUsesComponent}.
 * Если у тотема есть оставшиеся использования, уменьшает их и предотвращает смерть.
 * Когда использований не остается, тотем удаляется.
 */
@Mixin(LivingEntity.class)
public class LivingEntityTotemMixin {

    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
    private void onCheckTotemDeathProtection(DamageSource damageSource, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;

        // Check both hands for totem
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = entity.getItemInHand(hand);
            if (stack.is(Items.TOTEM_OF_UNDYING)) {
                TotemUsesComponent component = stack.get(TotemUsesComponent.TOTEM_USES.get());

                // If the totem has our custom component, handle multi-use logic
                if (component != null) {
                    if (component.canUse()) {
                        // Consume one use
                        TotemUsesComponent newComponent = component.consumeOne();
                        stack.set(TotemUsesComponent.TOTEM_USES.get(), newComponent);

                        // Apply totem effects (same as vanilla)
                        applyTotemEffects(entity, stack, damageSource, hand);

                        // If this was the last use, remove the totem
                        if (!newComponent.canUse()) {
                            stack.setCount(0);
                        }

                        // Cancel vanilla behavior - we handled it
                        cir.setReturnValue(true);
                        return;
                    } else {
                        // No uses left, let vanilla handle it (will return false)
                        cir.setReturnValue(false);
                        return;
                    }
                }
                // Vanilla totem without our component - let vanilla handle it via CommonHooks
                // Don't cancel, let the original method continue
            }
        }
    }

    @Unique
    private void applyTotemEffects(LivingEntity entity, ItemStack totem, DamageSource damageSource, InteractionHand hand) {
        // Copied from vanilla LivingEntity.checkTotemDeathProtection logic
        // Fire the LivingUseTotemEvent via CommonHooks
        if (CommonHooks.onLivingUseTotem(entity, damageSource, totem, hand)) {
            // Event was cancelled - don't apply effects
            return;
        }

        // Apply vanilla totem effects
        if (entity instanceof Player player) {
            player.awardStat(player.getStats().ITEM_USED.get(Items.TOTEM_OF_UNDYING), 1);
            net.minecraft.world.entity.player.Player playerCopy = player;
            net.minecraft.server.level.ServerPlayer serverPlayer = (net.minecraft.server.level.ServerPlayer) player;
            net.minecraft.stats.Stats.ITEM_USED.get(Items.TOTEM_OF_UNDYING).increment(serverPlayer);
            net.minecraft.advancements.CriteriaTriggers.USED_TOTEM.trigger(serverPlayer, totem);
        }

        // Remove effects cured by totem
        entity.removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.PROTECTED_BY_TOTEM);

        // Heal and apply effects
        entity.setHealth(1.0F);
        entity.clearFire();
        entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 900, 1));
        entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 100, 1));
        entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 800, 0));

        // Particles and sound
        entity.level().broadcastEntityEvent(entity, (byte) 35);
    }
}