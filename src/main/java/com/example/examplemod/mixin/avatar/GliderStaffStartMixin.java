package com.example.examplemod.mixin.avatar;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Prevents only the automatic Glider Staff insertion in AvatarMod's Airbender
 * starting gifts. All other starting gifts and element assignment behavior remain intact.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.ElementAssignment", remap = false)
public abstract class GliderStaffStartMixin {
    private static final ResourceLocation GLIDER_STAFF =
            ResourceLocation.fromNamespaceAndPath("avatarmod", "glider_staff");

    @Redirect(
            method = "bornGifts",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;)V",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private static void rootimpact$preventFreeGliderStaff(Inventory inventory, ItemStack stack) {
        if (!GLIDER_STAFF.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            inventory.placeItemBackInInventory(stack);
        }
    }
}
