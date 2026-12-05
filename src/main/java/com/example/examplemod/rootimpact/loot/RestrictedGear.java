package com.example.examplemod.rootimpact.loot;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Set;

/**
 * Снаряжение, которое не должно появляться в качестве лута:
 * железные, алмазные и незеритовые инструменты, оружие, броня и конская броня.
 * <p>
 * Не входит: слитки, алмазы, руды, древние обломки и шаблоны улучшения незерита —
 * их выпадение не ограничивается.
 */
public final class RestrictedGear {

    private static final Set<Item> ITEMS = Set.of(
            // Железо
            Items.IRON_SWORD, Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL, Items.IRON_HOE,
            Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS,
            Items.IRON_HORSE_ARMOR,
            // Алмаз
            Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE,
            Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS,
            Items.DIAMOND_HORSE_ARMOR,
            // Незерит
            Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE,
            Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS
    );

    private RestrictedGear() {
    }

    public static boolean isRestricted(Item item) {
        return ITEMS.contains(item);
    }
}
