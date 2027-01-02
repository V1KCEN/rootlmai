package com.example.examplemod.mixin.structure;

import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Replaces the Elytra item passed to the vanilla End City ship item frame.
 * The vanilla marker handler still creates the frame and applies its exact position and rotation;
 * this hook changes only the item argument, avoiding a second frame or a parallel spawn path.
 */
@Mixin(EndCityPieces.EndCityPiece.class)
public abstract class EndCityShipRewardMixin {

    @ModifyArg(
            method = "handleDataMarker",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;<init>(Lnet/minecraft/world/level/ItemLike;)V"
            ),
            index = 0
    )
    private ItemLike rootimpact$replaceShipElytra(ItemLike item) {
        return item == Items.ELYTRA ? Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE : item;
    }
}
