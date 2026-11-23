package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.tagri.TagRiComponent;
import com.example.examplemod.rootimpact.tagri.TagRiTags;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Миксин для отображения шкалы прочности (durability bar) на предметах с gentle-тегами.
 * <p>
 * Переопределяет методы {@link IItemExtension#isBarVisible(ItemStack)},
 * {@link IItemExtension#getBarWidth(ItemStack)} и
 * {@link IItemExtension#getBarColor(ItemStack)} для предметов, имеющих
 * {@link TagRiComponent} с gentle-тегом.
 */
@Mixin(Item.class)
public class ItemStackGentleBarMixin implements IItemExtension {

    /**
     * Проверяет, имеет ли стек gentle-тег.
     *
     * @param stack проверяемый стак
     * @return true, если у стака есть gentle-тег и gentleMax > 0
     */
    @Unique
    private boolean hasGentleTag(ItemStack stack) {
        TagRiComponent component = stack.get(TagRiComponent.TAG_RI.get());
        return component != null && component.hasGentleTag() && component.gentleMax() > 0;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        if (hasGentleTag(stack)) {
            return true;
        }
        // Delegate to the original implementation for other items
        return IItemExtension.super.isBarVisible(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        if (hasGentleTag(stack)) {
            TagRiComponent component = stack.get(TagRiComponent.TAG_RI.get());
            int gentleUses = component.gentleUses();
            int gentleMax = component.gentleMax();
            if (gentleMax > 0) {
                // Vanilla durability bar uses 13 pixels width
                return Math.round(13.0F * gentleUses / gentleMax);
            }
        }
        return IItemExtension.super.getBarWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        if (hasGentleTag(stack)) {
            TagRiComponent component = stack.get(TagRiComponent.TAG_RI.get());
            int gentleUses = component.gentleUses();
            int gentleMax = component.gentleMax();
            if (gentleMax > 0) {
                float ratio = (float) gentleUses / gentleMax;
                // Color gradient: green (full) -> yellow (half) -> red (low)
                if (ratio > 0.5f) {
                    // Green to yellow
                    return ChatFormatting.GREEN.getColor() + (int) ((ChatFormatting.YELLOW.getColor() - ChatFormatting.GREEN.getColor()) * (1.0f - ratio) * 2);
                } else {
                    // Yellow to red
                    return ChatFormatting.YELLOW.getColor() + (int) ((ChatFormatting.RED.getColor() - ChatFormatting.YELLOW.getColor()) * (0.5f - ratio) * 2);
                }
            }
        }
        return IItemExtension.super.getBarColor(stack);
    }
}