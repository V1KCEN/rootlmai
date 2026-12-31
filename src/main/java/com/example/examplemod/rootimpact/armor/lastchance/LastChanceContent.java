package com.example.examplemod.rootimpact.armor.lastchance;

import com.example.examplemod.ExampleMod;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SmithingTemplateItem;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.core.component.DataComponentType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.util.RandomSource;

import java.util.List;

/** Items and persistent item marker used by the Last Chance armor set. */
public final class LastChanceContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExampleMod.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExampleMod.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExampleMod.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LastChanceArmorMarker>> MARKER =
            COMPONENTS.registerComponentType("last_chance_armor",
                    builder -> builder.persistent(LastChanceArmorMarker.CODEC)
                            .networkSynchronized(LastChanceArmorMarker.STREAM_CODEC));

    public static final DeferredItem<Item> HELMET_TEMPLATE = ITEMS.register("last_chance_helmet_template",
            () -> template("helmet"));
    public static final DeferredItem<Item> CHESTPLATE_TEMPLATE = ITEMS.register("last_chance_chestplate_template",
            () -> template("chestplate"));
    public static final DeferredItem<Item> LEGGINGS_TEMPLATE = ITEMS.register("last_chance_leggings_template",
            () -> template("leggings"));
    public static final DeferredItem<Item> BOOTS_TEMPLATE = ITEMS.register("last_chance_boots_template",
            () -> template("boots"));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<LastChanceSmithingRecipe>>
            SMITHING_SERIALIZER = RECIPE_SERIALIZERS.register("last_chance_smithing", LastChanceSmithingRecipe.Serializer::new);

    private LastChanceContent() {
    }

    private static SmithingTemplateItem template(String piece) {
        return new SmithingTemplateItem(
                Component.translatable("item.examplemod.last_chance." + piece + ".applies_to"),
                Component.translatable("item.examplemod.last_chance.ingredients"),
                Component.translatable("item.examplemod.last_chance.upgrade_description"),
                Component.translatable("item.examplemod.last_chance.base_slot_description"),
                Component.translatable("item.examplemod.last_chance.addition_slot_description"),
                List.of(ResourceLocation.withDefaultNamespace("item/empty_armor_slot_" + piece)),
                List.of(ResourceLocation.withDefaultNamespace("item/empty_slot_ingot"))
        );
    }

    /** Selects one of the four piece templates with exactly equal probability. */
    public static Item randomTemplate(RandomSource random) {
        return switch (random.nextInt(4)) {
            case 0 -> HELMET_TEMPLATE.get();
            case 1 -> CHESTPLATE_TEMPLATE.get();
            case 2 -> LEGGINGS_TEMPLATE.get();
            default -> BOOTS_TEMPLATE.get();
        };
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
        ITEMS.register(modEventBus);
        RECIPE_SERIALIZERS.register(modEventBus);
    }
}
