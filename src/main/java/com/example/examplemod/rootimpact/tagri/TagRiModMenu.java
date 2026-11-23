package com.example.examplemod.rootimpact.tagri;

import com.example.examplemod.ExampleMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.modbus.ModMenu;
import net.neoforged.neoforge.registries.RegistryObject;

/**
 * ModMenu integration for the TagRi system.
 * Provides configuration options accessible via the ModMenu.
 */
public class TagRiModMenu {

    /**
     * Add TagRi configuration to ModMenu.
     * This should be called during mod initialization.
     */
    public static void register() {
        ModMenu.INSTANCE.addCategoriesBelow(
                ExampleMod.MODID,
                "tagri",
                Component.literal("ROOT IMPACT: TagRi").withStyle(ChatFormatting.GREEN),
                () -> Component.literal("ROOT IMPACT: TagRi system configuration")
        );

        ModMenu.INSTANCE.addConfig(ExampleMod.MODID, ExampleMod.rootImpactConfig(), "tagri.toml");

        // Add sub-categories for gentle tag settings
        ModMenu.INSTANCE.addConfig(ExampleMod.MODID, ExampleMod.rootImpactConfig(), "tagri_gentle.toml");
    }
}