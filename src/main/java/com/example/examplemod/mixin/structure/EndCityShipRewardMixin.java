package com.example.examplemod.mixin.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the End City ship's Elytra data marker at the exact point where vanilla
 * creates its item frame. This avoids querying entities during structure generation,
 * when newly spawned entities may not yet be visible through the world query.
 */
@Mixin(EndCityPieces.EndCityPiece.class)
public abstract class EndCityShipRewardMixin {
    @Shadow @Final protected StructurePlaceSettings placeSettings;

    @Inject(method = "handleDataMarker", at = @At("HEAD"), cancellable = true)
    private void rootimpact$replaceShipElytraMarker(String name, BlockPos pos,
                                                     ServerLevelAccessor level, RandomSource random,
                                                     BoundingBox box, CallbackInfo ci) {
        if (!name.startsWith("Elytra")) return;
        if (!box.isInside(pos) || !Level.isInSpawnableBounds(pos)) return;

        Direction facing = this.placeSettings.getRotation().rotate(Direction.SOUTH);
        ItemFrame frame = new ItemFrame(level.getLevel(), pos, facing);
        frame.setItem(new ItemStack(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE), false);
        level.addFreshEntity(frame);

        // Vanilla's handler would create an Elytra frame for this same marker.
        ci.cancel();
    }
}
