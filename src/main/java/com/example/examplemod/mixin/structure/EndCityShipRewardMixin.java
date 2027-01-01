package com.example.examplemod.mixin.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Moves the Spire trim reward to the End City ship's original Elytra frame.
 * The frame entity and its position/rotation are preserved.
 */
@Mixin(TemplateStructurePiece.class)
public abstract class EndCityShipRewardMixin {
    @Shadow @Final protected String templateName;

    @Inject(method = "postProcess", at = @At("RETURN"))
    private void rootimpact$replaceShipElytraWithSpire(WorldGenLevel level, StructureManager structureManager,
                                                        ChunkGenerator chunkGenerator, RandomSource random,
                                                        BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot,
                                                        CallbackInfo ci) {
        if (!EndCityPieces.EndCityPiece.class.isInstance(this)) return;
        if (!"ship".equals(this.templateName)) return;

        AABB searchBox = new AABB(
                chunkBox.minX(), chunkBox.minY(), chunkBox.minZ(),
                chunkBox.maxX() + 1.0D, chunkBox.maxY() + 1.0D, chunkBox.maxZ() + 1.0D
        );

        for (ItemFrame frame : level.getEntitiesOfClass(ItemFrame.class, searchBox,
                entity -> entity.getItem().is(Items.ELYTRA))) {
            frame.setItem(new ItemStack(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE));
            break;
        }
    }
}
