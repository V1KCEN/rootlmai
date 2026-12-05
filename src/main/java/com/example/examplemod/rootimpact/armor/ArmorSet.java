package com.example.examplemod.rootimpact.armor;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Шесть материалов брони, для которых действуют комплектные бонусы.
 * Пороги: 3/4 — надето минимум три элемента, 4/4 — все четыре.
 * Бонус 3/4 действует и при 4/4 (порог «минимум три»); процентный бонус веса кожи заменяется, а не суммируется.
 */
public enum ArmorSet {
    LEATHER("кожи", Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS),
    CHAINMAIL("кольчуги", Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS),
    IRON("железа", Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS),
    GOLD("золота", Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS),
    DIAMOND("алмаза", Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS),
    NETHERITE("незерита", Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);

    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private final String genitive;
    private final Item[] pieces;

    ArmorSet(String genitive, Item helmet, Item chestplate, Item leggings, Item boots) {
        this.genitive = genitive;
        this.pieces = new Item[]{helmet, chestplate, leggings, boots};
    }

    /** Название материала в родительном падеже («комплект кожи»). */
    public String genitive() {
        return genitive;
    }

    /** Сколько элементов этого комплекта надето (0..4). */
    public int countWorn(LivingEntity entity) {
        int count = 0;
        for (int i = 0; i < SLOTS.length; i++) {
            if (entity.getItemBySlot(SLOTS[i]).is(pieces[i])) {
                count++;
            }
        }
        return count;
    }

    /** Активный порог: 4 (4/4), 3 (3/4) или 0 (бонусов нет). */
    public int tier(LivingEntity entity) {
        int worn = countWorn(entity);
        return worn >= 4 ? 4 : (worn == 3 ? 3 : 0);
    }

    /** Относится ли предмет к этому комплекту. */
    public boolean isPiece(Item item) {
        for (Item piece : pieces) {
            if (piece == item) return true;
        }
        return false;
    }

    /** Комплект, к которому относится предмет, или null. */
    public static ArmorSet of(Item item) {
        for (ArmorSet set : values()) {
            if (set.isPiece(item)) return set;
        }
        return null;
    }

    /** Надет ли элемент комплекта в слот игрока (для подсчёта цвета кожи и др.). */
    public Item[] pieces() {
        return pieces.clone();
    }
}
