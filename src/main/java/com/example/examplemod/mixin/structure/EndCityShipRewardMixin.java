package com.example.examplemod.mixin.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla End City "Elytra" data-marker reward.
 *
 * In 1.21.1 EndCityPiece handles the "Elytra" marker directly and creates
 * the item frame itself. The template's entity NBT list is not the source
 * of this reward.
 */
@Mixin(EndCityPieces.EndCityPiece.class)
public abstract class EndCityShipRewardMixin {

    @Inject(method = "handleDataMarker", at = @At("HEAD"), cancellable = true, require = 1)
    private void rootimpact$replaceElytraDataMarker(
            String name,
            BlockPos pos,
            ServerLevelAccessor level,
            RandomSource random,
            BoundingBox box,
            CallbackInfo ci
    ) {
        if (name == null || !name.startsWith("Elytra")) {
            return;
        }

        // Match the vanilla handler's position checks.
        if (!box.isInside(pos) || !Level.isInSpawnableBounds(pos)) {
            return;
        }

        // Preserve the exact vanilla item-frame position and facing.
        Direction facing = ((TemplateStructurePiece) (Object) this)
                .getRotation()
                .rotate(Direction.SOUTH);

        ItemFrame frame = new ItemFrame(level.getLevel(), pos, facing);
        frame.setItem(new ItemStack(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE), false);
        level.addFreshEntity(frame);

        // Do not let vanilla create a second frame containing an Elytra.
        ci.cancel();
    }
}
