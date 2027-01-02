package com.example.examplemod.rootimpact.content;

import com.example.examplemod.ExampleMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Новые блоки и предметы ROOT IMPACT: Shattered Bedrock, Corrosion Ointment и пьедестал сигила.
 */
public final class ModContent {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExampleMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExampleMod.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExampleMod.MODID);

    /** Пьедестал возврата сигила. Сам Гнозис лежит над ним как вращающийся предмет ItemEntity. */
    public static final DeferredBlock<Block> SIGIL_PEDESTAL = BLOCKS.registerBlock(
            "sigil_pedestal",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(4.0F, 1200.0F)
                    .sound(SoundType.DEEPSLATE)
                    .lightLevel(state -> 3)
                    .pushReaction(PushReaction.BLOCK)
    );

    public static final DeferredItem<BlockItem> SIGIL_PEDESTAL_ITEM =
            ITEMS.registerSimpleBlockItem("sigil_pedestal", SIGIL_PEDESTAL);

    /** Раздробленный Бедрок: прочность 70, взрывоустойчивость 1200. */
    public static final DeferredBlock<Block> SHATTERED_BEDROCK = BLOCKS.registerBlock(
            "shattered_bedrock",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(70.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE)
                    .pushReaction(PushReaction.BLOCK)
    );

    public static final DeferredItem<BlockItem> SHATTERED_BEDROCK_ITEM =
            ITEMS.registerSimpleBlockItem("shattered_bedrock", SHATTERED_BEDROCK);

    /** Коррозионная мазь: стак 16, редкость EPIC (фиолетовое название). */
    public static final DeferredItem<Item> CORROSION_OINTMENT = ITEMS.registerItem(
            "corrosion_ointment",
            CorrosionOintmentItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)
    );

    public static final DeferredItem<Item> TRACKER_POWDER =
            ITEMS.registerItem("tracker_powder", TrackerPowderItem::new, new Item.Properties().stacksTo(16));

    public static final DeferredItem<Item> FINGERPRINT_POWDER =
            ITEMS.registerItem("fingerprint_powder", FingerprintPowderItem::new, new Item.Properties().stacksTo(16));

    public static final DeferredItem<Item> REVELATION_POWDER =
            ITEMS.registerItem("revelation_powder", RevelationPowderItem::new, new Item.Properties().stacksTo(16));

    public static final DeferredItem<Item> FULL_MOON_CALENDAR = ITEMS.registerItem(
            "full_moon_calendar", FullMoonCalendarItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    public static final net.neoforged.neoforge.registries.DeferredHolder<EntityType<?>, EntityType<RevelationPowderEntity>> REVELATION_POWDER_ENTITY =
            ENTITIES.register("revelation_powder", () -> EntityType.Builder.<RevelationPowderEntity>of(RevelationPowderEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("revelation_powder"));

    private ModContent() {
    }

    public static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(TRACKER_POWDER.get());
            event.accept(FINGERPRINT_POWDER.get());
            event.accept(REVELATION_POWDER.get());
            event.accept(FULL_MOON_CALENDAR.get());
        }
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        ENTITIES.register(modEventBus);
        modEventBus.addListener(ModContent::addToCreativeTabs);
    }
}
