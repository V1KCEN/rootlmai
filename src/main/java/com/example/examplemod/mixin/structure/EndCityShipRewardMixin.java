package com.example.examplemod.mixin.structure;

import com.example.examplemod.rootimpact.armor.lastchance.LastChanceContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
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

/** Replaces only the Elytra in an End City ship's original item frame during structure generation. */
@Mixin(TemplateStructurePiece.class)
public abstract class EndCityShipRewardMixin {
    @Shadow @Final protected String templateName;

    @Inject(method = "postProcess", at = @At("RETURN"))
    private void rootimpact$replaceShipElytra(WorldGenLevel level, StructureManager structureManager,
                                               ChunkGenerator chunkGenerator, RandomSource random,
                                               BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot,
                                               CallbackInfo ci) {
        if (!EndCityPieces.EndCityPiece.class.isInstance(this)) return;
        // EndCityPiece stores the raw piece name; makeTemplateLocation adds the end_city path.
        if (!"ship".equals(this.templateName)) return;

        AABB searchBox = new AABB(
                chunkBox.minX(), chunkBox.minY(), chunkBox.minZ(),
                chunkBox.maxX() + 1.0D, chunkBox.maxY() + 1.0D, chunkBox.maxZ() + 1.0D
        );
        for (ItemFrame frame : level.getEntitiesOfClass(ItemFrame.class, searchBox,
                entity -> entity.getItem().is(Items.ELYTRA))) {
            frame.setItem(new net.minecraft.world.item.ItemStack(LastChanceContent.randomTemplate(random)));
            // Exactly one Elytra item frame exists in the ship template. Do not touch other frames.
            break;
        }
    }
}
