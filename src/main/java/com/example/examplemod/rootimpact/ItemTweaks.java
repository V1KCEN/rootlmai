package com.example.examplemod.rootimpact;

import com.example.examplemod.rootimpact.food.PumpkinPieStackSizeHandler;
import net.minecraft.core.component.DataComponents;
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
    }
}
