package com.example.examplemod;

import com.example.examplemod.rootimpact.AnimalTransportHandler;
import com.example.examplemod.rootimpact.CombatModifierHandler;
import com.example.examplemod.rootimpact.PlayerWeightHandler;
import com.example.examplemod.rootimpact.WeightPenaltySystem;
import com.example.examplemod.rootimpact.WeightRegistry;
import com.example.examplemod.rootimpact.creative.CreativeLimitData;
import com.example.examplemod.rootimpact.creative.CreativeLimitHandler;
import com.example.examplemod.rootimpact.enderchest.EnderChestHandler;
import com.example.examplemod.rootimpact.food.FoodItems;
import com.example.examplemod.rootimpact.food.FoodSpoilageData;
import com.example.examplemod.rootimpact.food.FoodSpoilageManager;
import com.example.examplemod.rootimpact.food.FoodSpoilageRegistry;
import com.example.examplemod.rootimpact.food.PumpkinPieStackSizeHandler;
import com.example.examplemod.rootimpact.repair.RepairCountComponent;
import com.example.examplemod.rootimpact.repair.RepairHandler;
import com.example.examplemod.rootimpact.tagri.TagRiComponent;
import com.example.examplemod.rootimpact.tagri.TagRiHandler;
import com.example.examplemod.rootimpact.tagri.TotemUsesComponent;
import com.example.examplemod.rootimpact.tagri.EvokerTotemDropHandler;
import com.example.examplemod.rootimpact.trade.TradeFilter;
import com.example.examplemod.rootimpact.trade.TradeManager;
import com.example.examplemod.rootimpact.vanish.VanishHandler;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.world.entity.animal.frog.Tadpole;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(ExampleMod.MODID)
public class ExampleMod {
    public static final String MODID = "examplemod";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExampleMod(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("Root Impact: конструктор мода — начало инициализации.");

        modEventBus.addListener(this::commonSetup);

        // Регистрируем обработчики системы веса на NeoForge EVENT_BUS
        LOGGER.info("Root Impact: регистрация PlayerWeightHandler...");
        NeoForge.EVENT_BUS.register(new PlayerWeightHandler());
        LOGGER.info("Root Impact: PlayerWeightHandler зарегистрирован.");

        LOGGER.info("Root Impact: регистрация WeightPenaltySystem...");
        NeoForge.EVENT_BUS.register(new WeightPenaltySystem());
        LOGGER.info("Root Impact: WeightPenaltySystem зарегистрирован.");

        LOGGER.info("Root Impact: регистрация AnimalTransportHandler...");
        NeoForge.EVENT_BUS.register(new AnimalTransportHandler());
        LOGGER.info("Root Impact: AnimalTransportHandler зарегистрирован.");

        LOGGER.info("Root Impact: регистрация CombatModifierHandler...");
        NeoForge.EVENT_BUS.register(new CombatModifierHandler());
        // Сет джагернаута (незеритовая броня): тяжёлая, но очень защищённая
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.JuggernautArmorHandler());
        // Фильтр лута: железо/алмаз/незерит-снаряжение не выпадает из сундуков и мобов
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.loot.LootRestrictionHandler());
        // Трезубец: единственный источник — утопленник, 1%
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.loot.DrownedTridentHandler());
        // Комплектные бонусы брони (3/4, 4/4) и групповой бонус одинаковой экипировки (M4)
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.armor.ArmorSetBonusHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.armor.GroupUnityHandler());
        // Копирование данных игрока при возрождении (перезарядка алмазного комплекта, режим игры по тегу)
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.PlayerDataKeys());
        // Тег «creative»: ограниченный креатив, пока предмет в инвентаре
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.tagri.TagRiCreativeHandler());
        // Размер стака тыквенного пирога и прочность золотой брони (компоненты предметов по умолчанию)
        modEventBus.addListener(com.example.examplemod.rootimpact.ItemTweaks::onModifyDefaultComponents);
        LOGGER.info("Root Impact: CombatModifierHandler зарегистрирован.");

        LOGGER.info("Root Impact: регистрация RepairHandler...");
        NeoForge.EVENT_BUS.register(new RepairHandler());
        LOGGER.info("Root Impact: RepairHandler зарегистрирован.");

        LOGGER.info("Root Impact: регистрация TradeManager...");
        NeoForge.EVENT_BUS.register(new TradeManager());
        LOGGER.info("Root Impact: TradeManager зарегистрирован.");

        LOGGER.info("Root Impact: регистрация EnderChestHandler...");
        NeoForge.EVENT_BUS.register(new EnderChestHandler());
        LOGGER.info("Root Impact: EnderChestHandler зарегистрирован.");

        LOGGER.info("Root Impact: регистрация FoodSpoilageManager...");
        NeoForge.EVENT_BUS.register(new FoodSpoilageManager());
        LOGGER.info("Root Impact: FoodSpoilageManager зарегистрирован.");

        LOGGER.info("Root Impact: регистрация PumpkinPieStackSizeHandler...");
        NeoForge.EVENT_BUS.register(new PumpkinPieStackSizeHandler());
        LOGGER.info("Root Impact: PumpkinPieStackSizeHandler зарегистрирован.");

        LOGGER.info("Root Impact: регистрация CreativeLimitHandler...");
        NeoForge.EVENT_BUS.register(new CreativeLimitHandler());
        LOGGER.info("Root Impact: CreativeLimitHandler зарегистрирован.");

        LOGGER.info("Root Impact: регистрация VanishHandler...");
        NeoForge.EVENT_BUS.register(new VanishHandler());
        LOGGER.info("Root Impact: VanishHandler зарегистрирован.");

        LOGGER.info("Root Impact: регистрация TagRiHandler...");
        NeoForge.EVENT_BUS.register(new TagRiHandler());
        LOGGER.info("Root Impact: TagRiHandler зарегистрирован.");

        // Подмена награды корабля Края на шаблон «Шпиль» (включая уже созданные корабли).
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.structure.EndCityShipRewardHandler());
        // Пьедесталы и возврат сигилов в монолиты.
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.sigil.SigilCommands.Events());
        // Серверная система редактора шрамов: сохранение атласов и синхронизация при входе.
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.scars.ScarCommands.Events());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.scars.ScarNetworking.Events());

        LOGGER.info("Root Impact: регистрация EvokerTotemDropHandler...");
        NeoForge.EVENT_BUS.register(new EvokerTotemDropHandler());
        LOGGER.info("Root Impact: EvokerTotemDropHandler зарегистрирован.");

        // Регистрируем Data Components/reggistry на шине событий мода
        LOGGER.info("Root Impact: регистрация RepairCountComponent...");
        RepairCountComponent.register(modEventBus);
        LOGGER.info("Root Impact: RepairCountComponent зарегистрирован.");

        LOGGER.info("Root Impact: регистрация FoodSpoilageData...");
        FoodSpoilageData.register(modEventBus);
        LOGGER.info("Root Impact: FoodSpoilageData зарегистрирован.");

        LOGGER.info("Root Impact: регистрация CreativeLimitData...");
        CreativeLimitData.register(modEventBus);
        LOGGER.info("Root Impact: CreativeLimitData зарегистрирован.");

        LOGGER.info("Root Impact: регистрация TagRiComponent...");
        TagRiComponent.register(modEventBus);
        LOGGER.info("Root Impact: TagRiComponent зарегистрирован.");

        LOGGER.info("Root Impact: регистрация TotemUsesComponent...");
        TotemUsesComponent.register(modEventBus);
        LOGGER.info("Root Impact: TotemUsesComponent зарегистрирован.");

        LOGGER.info("Root Impact: регистрация FoodItems...");
        FoodItems.register(modEventBus);
        // Shattered Bedrock и Corrosion Ointment
        com.example.examplemod.rootimpact.content.ModContent.register(modEventBus);
        com.example.examplemod.rootimpact.armor.lastchance.LastChanceContent.register(modEventBus);
        // Гнозис (предмет и компонент) и необязательная совместимость с Avatar: Bending Arts
        com.example.examplemod.rootimpact.compat.avatar.GnosisContent.register(modEventBus);
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.compat.avatar.AvatarCompat.Events());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate.Events());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.compat.avatar.AvatarAccessManager());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.content.CorrosionHandler());
        // Порошки разведки и криминалистики: следы, журнал взаимодействий, облака разоблачения
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.forensics.PlayerTrails());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.forensics.InteractionLogHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.content.RevelationClouds());
        // Limited Lives (жизни, призрак, команды /livesri) и переход Limited Creative -> Survival при 1 HP
        // Выпадение доли минералов при смерти (между Deathdrop и Limited Lives)
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.MineralDeathDropHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.lives.LivesHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.lives.GhostHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.creative.CreativeLimitHealthGuard());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.armor.lastchance.LastChanceHandler());
        // Serializer глобального модификатора лута (фильтр железа/алмаза/незерита)
        com.example.examplemod.rootimpact.loot.LootRestrictionHandler.register(modEventBus);
        LOGGER.info("Root Impact: FoodItems зарегистрирован.");

        // Регистрируем конфиг Root Impact
        LOGGER.info("Root Impact: регистрация конфига...");
        modContainer.registerConfig(ModConfig.Type.SERVER, RootImpactConfig.SERVER_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, RootImpactConfig.CLIENT_SPEC);
        LOGGER.info("Root Impact: конфиг зарегистрирован.");

        LOGGER.info("Root Impact: конструктор мода — инициализация завершена.");
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Root Impact: commonSetup — начало.");

        // ROOT IMPACT: головастик — единственная «детская» форма, которая НЕ наследуется от
        // AgeableMob (Tadpole extends AbstractFish extends WaterAnimal extends PathfinderMob),
        // поэтому AgeableMobAgingMixin его не покрывает. У головастика своя механика возраста
        // (Tadpole.aiStep -> setAge(this.age + 1) каждый тик) и своя ванильная константа
        // ticksToBeFrog = 24000 тиков, которая и определяет превращение в лягушку.
        // Утраиваем порог: 24000 -> 72000, то есть естественное взросление ровно в 3 раза медленнее.
        // Сам счётчик Age и кормление (ageUp -> getSpeedUpSecondsWhenFeeding) остаются ванильными.
        Tadpole.ticksToBeFrog = Tadpole.ticksToBeFrog * 3;
        LOGGER.info("Root Impact: Tadpole.ticksToBeFrog = {} (взросление головастика в 3 раза медленнее).", Tadpole.ticksToBeFrog);

        // Подтверждение активной механики возраста (полезно для проверки, что запущена именно эта сборка).
        LOGGER.info("Root Impact: замедление возраста АКТИВНО — взросление детёнышей и breeding cooldown ×3 медленнее (миксин AgeableMobAgingMixin, 1 изменение возраста за 3 тика).");

        // Инициализируем реестр весов
        WeightRegistry.init();
        LOGGER.info("Root Impact: система веса инициализирована.");

        // Инициализируем реестр сроков хранения еды
        FoodSpoilageRegistry.init();
        LOGGER.info("Root Impact: реестр сроков хранения еды инициализирован.");

        // Применяем правила торговли к жителям
        // commonSetup идёт параллельно с другими модами, а VillagerTrades.TRADES — общая статическая карта.
        event.enqueueWork(() -> {
            com.example.examplemod.rootimpact.food.FoodSpoilageRegistry.auditAllFoods();
            com.example.examplemod.rootimpact.compat.avatar.AvatarCompat.init();
            LOGGER.info("Root Impact: применение правил торговли...");
            TradeFilter.apply();
            LOGGER.info("Root Impact: правила торговли применены.");
        });

        LOGGER.info("Root Impact: commonSetup — завершён.");
    }
}