package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.armor.lastchance.LastChanceArmorMarker;
import com.example.examplemod.rootimpact.armor.lastchance.LastChanceContent;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds the persistent Last Chance marker only when the vanilla Spire armor trim
 * is applied. The vanilla trim result and its visual trim components are preserved.
 */
@Mixin(SmithingTrimRecipe.class)
public abstract class LastChanceSpireTrimMixin {

    @Inject(method = "assemble", at = @At("RETURN"))
    private void rootimpact$markSpireTrimmedArmor(SmithingRecipeInput input,
                                                   HolderLookup.Provider registries,
                                                   CallbackInfoReturnable<ItemStack> cir) {
        if (!input.template().is(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE)) return;
        if (!(input.base().getItem() instanceof ArmorItem armor)) return;

        String piece = switch (armor.getEquipmentSlot()) {
            case HEAD -> "helmet";
            case CHEST -> "chestplate";
            case LEGS -> "leggings";
            case FEET -> "boots";
            default -> null;
        };
        if (piece == null) return;

        ItemStack result = cir.getReturnValue();
        if (result.isEmpty()) return;

        result.set(LastChanceContent.MARKER.get(),
                new LastChanceArmorMarker(LastChanceArmorMarker.SET_ID, piece));
    }
}
