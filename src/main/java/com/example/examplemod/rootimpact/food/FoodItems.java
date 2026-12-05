package com.example.examplemod.rootimpact.food;

import com.example.examplemod.ExampleMod;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Регистрация предметов системы порчи еды (раздел 10 ROOT_IMPACT_SPEC.md).
 * <p>
 * Регистрирует Rotten Food — предмет, заменяющий испорченную еду.
 */
public class FoodItems {

    /** DeferredRegister для предметов мода */
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(ExampleMod.MODID);

    /** Rotten Food — испорченная еда */
    public static final DeferredItem<Item> ROTTEN_FOOD = ITEMS.registerItem(
            "rotten_food",
            props -> new RottenFoodItem(props.food(RottenFoodItem.createFoodProperties())),
            new Item.Properties().stacksTo(64)
    );

    /**
     * Регистрирует предметы на шину событий мода.
     * Должен вызываться из конструктора {@link ExampleMod}.
     */
    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
