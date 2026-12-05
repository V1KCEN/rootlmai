package com.example.examplemod.rootimpact.loot;

import com.example.examplemod.ExampleMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Ограничение лута: железное/алмазное/незеритовое снаряжение не выпадает ни из сундуков и прочих
 * таблиц лута (через {@link RestrictLootModifier}), ни с мобов, которые носят такое снаряжение
 * (через {@link LivingDropsEvent}). Шаблоны улучшения незерита не затрагиваются.
 * Дропы игроков (смерть) не фильтруются.
 */
public class LootRestrictionHandler {

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExampleMod.MODID);

    static {
        LOOT_MODIFIERS.register("restrict_gear", () -> RestrictLootModifier.CODEC);
    }

    /** Регистрирует serializer глобального модификатора лута. Вызывается из конструктора мода. */
    public static void register(IEventBus modEventBus) {
        LOOT_MODIFIERS.register(modEventBus);
    }

    @SubscribeEvent
    public void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player) return;
        event.getDrops().removeIf(drop -> RestrictedGear.isRestricted(drop.getItem().getItem()));
    }
}
