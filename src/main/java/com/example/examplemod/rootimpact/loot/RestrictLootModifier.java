package com.example.examplemod.rootimpact.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Глобальный модификатор лута: вырезает из любого сгенерированного лута
 * железное/алмазное/незеритовое снаряжение (см. {@link RestrictedGear}).
 * Подключается через data/neoforge/loot_modifiers/global_loot_modifiers.json.
 */
public class RestrictLootModifier extends LootModifier {

    private static final ResourceLocation END_CITY_TREASURE_TABLE =
            ResourceLocation.withDefaultNamespace("chests/end_city_treasure");

    public static final MapCodec<RestrictLootModifier> CODEC = RecordCodecBuilder.mapCodec(
            inst -> codecStart(inst).apply(inst, RestrictLootModifier::new));

    public RestrictLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        // Трезубец из таблиц лута тоже вырезается: единственный источник — DrownedTridentHandler (1%).
        generatedLoot.removeIf(stack -> RestrictedGear.isRestricted(stack.getItem()) || stack.is(Items.TRIDENT));

        // End City chest loot must not contain either reward after the reward was moved to the ship frame.
        // Match only the root End City treasure table; do not remove Spire or Elytra from unrelated loot.
        if (END_CITY_TREASURE_TABLE.equals(context.getQueriedLootTableId())) {
            generatedLoot.removeIf(stack ->
                    stack.is(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE)
                            || stack.is(Items.ELYTRA));
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
