package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.tagri.TotemUsesComponent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Многоразовый тотем бессмертия.
 * <p>
 * Ванильный {@code checkTotemDeathProtection} сам применяет все эффекты, статистику и триггер достижения
 * и затем уменьшает стак на 1. Мы подменяем только этот вызов {@code shrink}: если после использования
 * остаются заряды ({@link TotemUsesComponent}, по умолчанию 3), стак не уменьшается — уменьшается счётчик.
 * После третьего срабатывания тотем расходуется как обычно.
 */
@Mixin(LivingEntity.class)
public class LivingEntityTotemMixin {

    @Redirect(
            method = "checkTotemDeathProtection",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V")
    )
    private void root$consumeTotemUse(ItemStack stack, int amount) {
        if (stack.is(Items.TOTEM_OF_UNDYING)) {
            // Тотем без компонента (креатив, /give, чужой лут) считается новым: 3 использования
            TotemUsesComponent component = stack.getOrDefault(
                    TotemUsesComponent.TOTEM_USES.get(), new TotemUsesComponent(TotemUsesComponent.DEFAULT_USES));
            if (component.canUse()) {
                TotemUsesComponent next = component.consumeOne();
                if (next.canUse()) {
                    stack.set(TotemUsesComponent.TOTEM_USES.get(), next);
                    return; // остались заряды — тотем сохраняется
                }
            }
        }
        stack.shrink(amount);
    }
}
