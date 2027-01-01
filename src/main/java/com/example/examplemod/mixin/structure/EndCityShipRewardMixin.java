package com.example.examplemod.mixin.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Locale;

/**
 * Replaces the Elytra item stored in the End City ship's item-frame entity data
 * before the frame is spawned. This avoids depending on WorldGenRegion entity queries.
 */
@Mixin(TemplateStructurePiece.class)
public abstract class EndCityShipRewardMixin {
    @Shadow @Final protected String templateName;
    @Shadow protected StructurePlaceSettings placeSettings;

    @Unique
    private boolean rootimpact$spireProcessorInstalled;

    @Unique
    private static final StructureProcessor ROOT$SPIRE_REWARD_PROCESSOR = new StructureProcessor() {
        @Override
        protected StructureProcessorType<?> getType() {
            return StructureProcessorType.NOP;
        }

        @Override
        public StructureTemplate.StructureEntityInfo processEntity(
                LevelReader world,
                BlockPos seedPos,
                StructureTemplate.StructureEntityInfo rawEntityInfo,
                StructureTemplate.StructureEntityInfo entityInfo,
                StructurePlaceSettings placementSettings,
                StructureTemplate template
        ) {
            CompoundTag entityNbt = entityInfo.nbt;
            String entityId = entityNbt.getString("id");
            if (!"minecraft:item_frame".equals(entityId)
                    && !"minecraft:glow_item_frame".equals(entityId)) {
                return entityInfo;
            }

            CompoundTag itemNbt = entityNbt.getCompound("Item");
            if (!"minecraft:elytra".equals(itemNbt.getString("id"))) {
                return entityInfo;
            }

            CompoundTag replacementNbt = entityNbt.copy();
            replacementNbt.getCompound("Item").putString("id", "minecraft:spire_armor_trim_smithing_template");
            return new StructureTemplate.StructureEntityInfo(
                    entityInfo.pos, entityInfo.blockPos, replacementNbt
            );
        }
    };

    @Inject(method = "postProcess", at = @At("HEAD"))
    private void rootimpact$installShipRewardProcessor(
            net.minecraft.world.level.WorldGenLevel level,
            net.minecraft.world.level.StructureManager structureManager,
            net.minecraft.world.level.chunk.ChunkGenerator chunkGenerator,
            net.minecraft.util.RandomSource random,
            net.minecraft.world.level.levelgen.structure.BoundingBox chunkBox,
            net.minecraft.world.level.ChunkPos chunkPos,
            BlockPos pivot,
            CallbackInfo ci
    ) {
        if (!EndCityPieces.EndCityPiece.class.isInstance(this)) return;
        if (!rootimpact$isShipTemplate(this.templateName)) return;
        if (rootimpact$spireProcessorInstalled) return;

        this.placeSettings.addProcessor(ROOT$SPIRE_REWARD_PROCESSOR);
        rootimpact$spireProcessorInstalled = true;
    }

    @Unique
    private static boolean rootimpact$isShipTemplate(String name) {
        if (name == null || name.isBlank()) return false;
        String normalized = name.toLowerCase(Locale.ROOT).replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        String leaf = normalized.substring(slash + 1);
        int namespace = leaf.lastIndexOf(':');
        if (namespace >= 0) leaf = leaf.substring(namespace + 1);
        return "ship".equals(leaf);
    }
}
