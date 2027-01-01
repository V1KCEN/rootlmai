package com.example.examplemod.mixin.structure;

import com.example.examplemod.StructureTemplateEntityAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/**
 * Edits the ship template's stored entity data before placement.
 *
 * The template entity list is the source used by StructureTemplate when it creates
 * item frames. Editing this list is deterministic and does not rely on querying
 * entities in a partially generated WorldGenRegion.
 */
@Mixin(StructureTemplate.class)
public abstract class StructureTemplateEntityListMixin implements StructureTemplateEntityAccess {
    @Shadow @Final private List<StructureTemplate.StructureEntityInfo> entityInfoList;

    @Override
    public void rootimpact$replaceShipElytraWithSpire() {
        for (int i = 0; i < this.entityInfoList.size(); i++) {
            StructureTemplate.StructureEntityInfo entityInfo = this.entityInfoList.get(i);
            CompoundTag entityNbt = entityInfo.nbt;
            String entityId = entityNbt.getString("id");

            if (!"minecraft:item_frame".equals(entityId)
                    && !"minecraft:glow_item_frame".equals(entityId)) {
                continue;
            }

            CompoundTag itemNbt = entityNbt.getCompound("Item");
            if (!"minecraft:elytra".equals(itemNbt.getString("id"))) {
                continue;
            }

            CompoundTag replacementNbt = entityNbt.copy();
            replacementNbt.getCompound("Item")
                    .putString("id", "minecraft:spire_armor_trim_smithing_template");

            this.entityInfoList.set(i, new StructureTemplate.StructureEntityInfo(
                    entityInfo.pos, entityInfo.blockPos, replacementNbt
            ));
            return;
        }
    }
}
