package com.example.examplemod.rootimpact.structure;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.bus.api.SubscribeEvent;

/**
 * Compatibility fallback for End City ships generated before the data-marker fix was installed.
 * It only touches Elytra frames whose position belongs to a vanilla End City structure.
 */
public final class EndCityShipRewardHandler {

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!Level.END.equals(level.dimension())) return;
        if (!(event.getEntity() instanceof ItemFrame frame)) return;
        if (!frame.getItem().is(Items.ELYTRA)) return;

        Structure endCity = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(BuiltinStructures.END_CITY);
        if (endCity == null) return;

        StructureStart start = level.structureManager().getStructureWithPieceAt(frame.blockPosition(), endCity);
        if (start == null || !start.isValid()) return;

        frame.setItem(new ItemStack(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE), false);
    }
}
