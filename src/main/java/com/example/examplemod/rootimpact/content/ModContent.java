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
 * Новые блоки и предметы ROOT IMPACT: Shattered Bedrock и Corrosion Ointment.
 * Никаких рецептов, лута и способов добычи у них нет (кроме выпадения Shattered Bedrock при добыче
 * незеритовой киркой — см. data/examplemod/loot_table/blocks/shattered_bedrock.json).
 */
public final class ModContent {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExampleMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExampleMod.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExampleMod.MODID);

    /**
     * Раздробленный Бедрок: полный блок, прочность 70, взрывоустойчивость 1200 (не «неразрушаемый»),
     * не светится, не падает, не двигается поршнями. Дроп — только с незеритовой кирки (loot table).
     */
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

    /** Порошок следопыта: проявляет недавние следы игроков. */
    public static final DeferredItem<Item> TRACKER_POWDER = ITEMS.registerItem(
            "tracker_powder", TrackerPowderItem::new, new Item.Properties().stacksTo(16));

    /** Порошок-проявитель: история взаимодействий с блоком. */
    public static final DeferredItem<Item> FINGERPRINT_POWDER = ITEMS.registerItem(
            "fingerprint_powder", FingerprintPowderItem::new, new Item.Properties().stacksTo(16));

    /** Порошок разоблачения: бросаемый предмет. */
    public static final DeferredItem<Item> REVELATION_POWDER = ITEMS.registerItem(
            "revelation_powder", RevelationPowderItem::new, new Item.Properties().stacksTo(16));

    /** Календарь полнолуний: показывает прогноз на основе времени текущего мира и AvatarMod. */
    public static final DeferredItem<Item> FULL_MOON_CALENDAR = ITEMS.registerItem(
            "full_moon_calendar", FullMoonCalendarItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    /** Rare blueprint replacing AvatarMod's direct Glider Staff Taiga loot. */
    public static final DeferredItem<Item> AIR_NOMAD_BLUEPRINT = ITEMS.registerItem(
            "air_nomad_blueprint", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    /** Crafting component required to assemble the original AvatarMod Glider Staff. */
    public static final DeferredItem<Item> AERO_CORE = ITEMS.registerItem(
            "aero_core", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    /** Снаряд брошенного порошка разоблачения. */
    public static final net.neoforged.neoforge.registries.DeferredHolder<EntityType<?>, EntityType<RevelationPowderEntity>> REVELATION_POWDER_ENTITY =
            ENTITIES.register("revelation_powder", () -> EntityType.Builder.<RevelationPowderEntity>of(RevelationPowderEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("revelation_powder"));

    private ModContent() {
    }

    /** Три порошка показываются во вкладке «Инструменты и утилиты». Мазь и Раздробленный Бедрок во вкладки не добавляются. */
    public static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(TRACKER_POWDER.get());
            event.accept(FINGERPRINT_POWDER.get());
            event.accept(REVELATION_POWDER.get());
            event.accept(FULL_MOON_CALENDAR.get());
            event.accept(AIR_NOMAD_BLUEPRINT.get());
            event.accept(AERO_CORE.get());
        }
    }

    /** Регистрирует блоки и предметы на шине мода. Вызывается из конструктора {@link ExampleMod}. */
    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        ENTITIES.register(modEventBus);
        modEventBus.addListener(ModContent::addToCreativeTabs);
    }
}
