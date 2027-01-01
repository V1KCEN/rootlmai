package com.example.examplemod.rootimpact;

import com.example.examplemod.rootimpact.food.PumpkinPieStackSizeHandler;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.fml.ModList;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

/**
 * Изменения значений предметов по умолчанию через {@link ModifyDefaultComponentsEvent}
 * (штатный механизм NeoForge; шина событий мода). Значения реально меняют свойства предмета:
 * размер стака и максимальную прочность.
 * <pre>
 * Тыквенный пирог: стак 16 -> {@value PumpkinPieStackSizeHandler#MAX_STACK}
 * Золотая броня (макс. прочность):  шлем 77 -> 120, нагрудник 112 -> 175, поножи 105 -> 165, ботинки 91 -> 140
 * </pre>
 * Железная броня для сравнения: 165 / 240 / 225 / 195 — золото остаётся слабее железа (≈73%).
 */
public final class ItemTweaks {

    public static final int GOLD_HELMET_DURABILITY = 120;
    public static final int GOLD_CHESTPLATE_DURABILITY = 175;
    public static final int GOLD_LEGGINGS_DURABILITY = 165;
    public static final int GOLD_BOOTS_DURABILITY = 140;

    private ItemTweaks() {
    }

    public static void onModifyDefaultComponents(ModifyDefaultComponentsEvent event) {
        event.modify(Items.PUMPKIN_PIE, builder -> builder.set(DataComponents.MAX_STACK_SIZE, PumpkinPieStackSizeHandler.MAX_STACK));

        event.modify(Items.GOLDEN_HELMET, builder -> builder.set(DataComponents.MAX_DAMAGE, GOLD_HELMET_DURABILITY));
        event.modify(Items.GOLDEN_CHESTPLATE, builder -> builder.set(DataComponents.MAX_DAMAGE, GOLD_CHESTPLATE_DURABILITY));
        event.modify(Items.GOLDEN_LEGGINGS, builder -> builder.set(DataComponents.MAX_DAMAGE, GOLD_LEGGINGS_DURABILITY));
        event.modify(Items.GOLDEN_BOOTS, builder -> builder.set(DataComponents.MAX_DAMAGE, GOLD_BOOTS_DURABILITY));

        // Steel Jian: replace its default item attributes, not the damage dealt by combat events.
        // Player base ATTACK_DAMAGE is 1.0; +2.0 therefore gives exactly 3.0 HP on a neutral hit.
        // Keep the original attack-speed modifier (-2.2). Other AvatarMod weapons are untouched.
        if (ModList.get().isLoaded("avatarmod")) {
            ResourceLocation steelJianId = ResourceLocation.fromNamespaceAndPath("avatarmod", "steel_jian");
            BuiltInRegistries.ITEM.getOptional(steelJianId).ifPresent(steelJian -> {
                ItemAttributeModifiers modifiers = ItemAttributeModifiers.builder()
                        .add(Attributes.ATTACK_DAMAGE,
                                new AttributeModifier(
                                        ResourceLocation.fromNamespaceAndPath("examplemod", "steel_jian_attack_damage"),
                                        2.0D,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .add(Attributes.ATTACK_SPEED,
                                new AttributeModifier(
                                        ResourceLocation.fromNamespaceAndPath("examplemod", "steel_jian_attack_speed"),
                                        -2.2D,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .build();

                event.modify(steelJian,
                        builder -> builder.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers));
            });
        }
    }
}
