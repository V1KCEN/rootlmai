package com.example.examplemod.rootimpact.armor.lastchance;

import com.example.examplemod.ExampleMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponentType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Persistent item marker used to identify Spire-trimmed armor in the Last Chance set. */
public final class LastChanceContent {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExampleMod.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LastChanceArmorMarker>> MARKER =
            COMPONENTS.registerComponentType("last_chance_armor",
                    builder -> builder.persistent(LastChanceArmorMarker.CODEC)
                            .networkSynchronized(LastChanceArmorMarker.STREAM_CODEC));

    private LastChanceContent() {
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }
}
