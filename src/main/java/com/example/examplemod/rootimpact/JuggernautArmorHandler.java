package com.example.examplemod.rootimpact;

import com.example.examplemod.ExampleMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * "Сет джагернаута" — незеритовая броня.
 * <p>
 * Вес каждой части значительно выше обычного (см. {@link WeightRegistry}: полный комплект = 328,
 * то есть 80% от первого порога веса), но взамен даёт заметно больше брони и твёрдости (toughness).
 * Бонусы добавляются отдельными модификаторами поверх ванильных, поэтому ванильные значения не затрагиваются.
 * <p>
 * Значения собраны в константах ниже — их легко подкрутить после игровых тестов.
 */
public class JuggernautArmorHandler {

    // Бонус брони по слотам (ваниль: 3 / 8 / 6 / 3 = 20; станет 4 / 11 / 8 / 4 = 27)
    private static final double HELMET_ARMOR_BONUS = 1.0;
    private static final double CHESTPLATE_ARMOR_BONUS = 3.0;
    private static final double LEGGINGS_ARMOR_BONUS = 2.0;
    private static final double BOOTS_ARMOR_BONUS = 1.0;

    // Бонус твёрдости на каждую часть (ваниль 3 -> 4, итого 16 за комплект)
    private static final double TOUGHNESS_BONUS = 1.0;

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, path);
    }

    @SubscribeEvent
    public void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        Item item = stack.getItem();

        if (item == Items.NETHERITE_HELMET) {
            add(event, "juggernaut_helmet", HELMET_ARMOR_BONUS, EquipmentSlotGroup.HEAD);
        } else if (item == Items.NETHERITE_CHESTPLATE) {
            add(event, "juggernaut_chestplate", CHESTPLATE_ARMOR_BONUS, EquipmentSlotGroup.CHEST);
        } else if (item == Items.NETHERITE_LEGGINGS) {
            add(event, "juggernaut_leggings", LEGGINGS_ARMOR_BONUS, EquipmentSlotGroup.LEGS);
        } else if (item == Items.NETHERITE_BOOTS) {
            add(event, "juggernaut_boots", BOOTS_ARMOR_BONUS, EquipmentSlotGroup.FEET);
        }
    }

    private static void add(ItemAttributeModifierEvent event, String name, double armorBonus, EquipmentSlotGroup slot) {
        event.addModifier(Attributes.ARMOR,
                new AttributeModifier(id(name + "_armor"), armorBonus, AttributeModifier.Operation.ADD_VALUE), slot);
        event.addModifier(Attributes.ARMOR_TOUGHNESS,
                new AttributeModifier(id(name + "_toughness"), TOUGHNESS_BONUS, AttributeModifier.Operation.ADD_VALUE), slot);
    }

    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        if (isJuggernautPiece(event.getItemStack().getItem())) {
            event.getToolTip().add(Component.literal("Сильно выше вес, но сильно больше защиты")
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    public static boolean isJuggernautPiece(Item item) {
        return item == Items.NETHERITE_HELMET
                || item == Items.NETHERITE_CHESTPLATE
                || item == Items.NETHERITE_LEGGINGS
                || item == Items.NETHERITE_BOOTS;
    }
}
