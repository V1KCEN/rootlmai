package com.example.examplemod.mixin.structure;

import com.example.examplemod.StructureTemplateEntityAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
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
 * Replaces the Elytra in the End City ship's stored item-frame NBT before the
 * structure template places any of its entities.
 */
@Mixin(TemplateStructurePiece.class)
public abstract class EndCityShipRewardMixin {
    @Shadow @Final protected String templateName;
    @Shadow protected StructureTemplate template;

    @Inject(method = "postProcess", at = @At("HEAD"), require = 1)
    private void rootimpact$replaceShipTemplateReward(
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
        if (this.template == null) return;

        ((StructureTemplateEntityAccess) (Object) this.template)
                .rootimpact$replaceShipElytraWithSpire();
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
