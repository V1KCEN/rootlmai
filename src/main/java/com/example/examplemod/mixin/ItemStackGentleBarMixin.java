package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.tagri.TagRiComponent;
import com.example.examplemod.rootimpact.tagri.TotemUsesComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Шкала прочности (durability bar) для предметов с «зарядами»:
 * <ul>
 *   <li>предметы с gentle-тегом ({@code /tagri gentle*});</li>
 *   <li>тотем бессмертия — остаток использований ({@link TotemUsesComponent}, по умолчанию 3).</li>
 * </ul>
 * Инъекции в {@link Item#isBarVisible}, {@link Item#getBarWidth} и {@link Item#getBarColor}.
 * Остальные предметы используют ванильное поведение.
 */
@Mixin(Item.class)
public class ItemStackGentleBarMixin {

    /** Компонент, если у стака есть gentle-тег с положительным максимумом; иначе null. */
    @Unique
    private static TagRiComponent root$gentle(ItemStack stack) {
        TagRiComponent component = stack.get(TagRiComponent.TAG_RI.get());
        if (component != null && component.hasGentleTag() && component.gentleMax() > 0) {
            return component;
        }
        return null;
    }

    /** Оставшиеся использования тотема (0..DEFAULT_USES); -1 если это не тотем. */
    @Unique
    private static int root$totemUses(ItemStack stack) {
        if (!stack.is(Items.TOTEM_OF_UNDYING)) return -1;
        TotemUsesComponent component = stack.get(TotemUsesComponent.TOTEM_USES.get());
        return component != null ? component.uses() : TotemUsesComponent.DEFAULT_USES;
    }

    @Inject(method = "isBarVisible", at = @At("HEAD"), cancellable = true)
    private void root$onBarVisible(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (root$totemUses(stack) >= 0 || root$gentle(stack) != null) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getBarWidth", at = @At("HEAD"), cancellable = true)
    private void root$onBarWidth(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        int totem = root$totemUses(stack);
        if (totem >= 0) {
            cir.setReturnValue(Math.round(13.0F * totem / TotemUsesComponent.DEFAULT_USES));
            return;
        }
        TagRiComponent component = root$gentle(stack);
        if (component != null) {
            // Ванильная шкала имеет ширину 13 пикселей
            cir.setReturnValue(Math.round(13.0F * component.gentleUses() / component.gentleMax()));
        }
    }

    @Inject(method = "getBarColor", at = @At("HEAD"), cancellable = true)
    private void root$onBarColor(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        int totem = root$totemUses(stack);
        if (totem >= 0) {
            cir.setReturnValue(Mth.hsvToRgb(Math.max(0.0F, (float) totem / TotemUsesComponent.DEFAULT_USES) / 3.0F, 1.0F, 1.0F));
            return;
        }
        TagRiComponent component = root$gentle(stack);
        if (component != null) {
            // Градиент как у ванильной прочности: зелёный (полная) -> жёлтый -> красный (пустая)
            float ratio = Math.max(0.0F, (float) component.gentleUses() / component.gentleMax());
            cir.setReturnValue(Mth.hsvToRgb(ratio / 3.0F, 1.0F, 1.0F));
        }
    }
}
