package com.example.examplemod;

import net.neoforged.neoforge.common.ModConfigSpec;

public class RootImpactConfig {

    // === СЕРВЕРНАЯ КОНФИГУРАЦИЯ ===
    private static final ModConfigSpec.Builder SERVER_BUILDER = new ModConfigSpec.Builder();

    // Максимальный вес игрока
    public static final ModConfigSpec.DoubleValue MAX_WEIGHT = SERVER_BUILDER
            .comment("Максимальный вес, который может нести игрок (по умолчанию 1000)")
            .defineInRange("maxWeight", 1000.0, 1.0, 100000.0);

    // Множитель веса содержимого шалкера (0.65 = -35%)
    public static final ModConfigSpec.DoubleValue SHULKER_CONTENT_MULTIPLIER = SERVER_BUILDER
            .comment("Множитель веса содержимого шалкера (0.65 = -35%)")
            .defineInRange("shulkerContentMultiplier", 0.65, 0.0, 1.0);

    // Пороги штрафов (в процентах от maxWeight)
    public static final ModConfigSpec.DoubleValue THRESHOLD_SPRINT = SERVER_BUILDER
            .comment("Порог ступени 1: повышенный расход голода при спринте (доля от maxWeight)")
            .defineInRange("thresholdSprint", 0.41, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue THRESHOLD_SLOWNESS_1 = SERVER_BUILDER
            .comment("Порог ступени 2: Slowness II, падать больнее, запрет элитр (доля от maxWeight)")
            .defineInRange("thresholdSlowness1", 0.66, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue THRESHOLD_SLOWNESS_2 = SERVER_BUILDER
            .comment("Порог ступени 3: Slowness III (доля от maxWeight)")
            .defineInRange("thresholdSlowness2", 0.81, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue THRESHOLD_SLOWNESS_3 = SERVER_BUILDER
            .comment("Порог ступени 4: Slowness IV + Mining Fatigue II, урон от падения x1.5 (доля от maxWeight)")
            .defineInRange("thresholdSlowness3", 0.96, 0.0, 1.0);

    // Модификаторы урона (раздел 6)
    public static final ModConfigSpec.DoubleValue SWORD_DAMAGE_MULTIPLIER = SERVER_BUILDER
            .comment("Множитель урона мечей (0.5 = -50%)")
            .defineInRange("swordDamageMultiplier", 0.5, 0.01, 1.0);

    public static final ModConfigSpec.DoubleValue AXE_DAMAGE_MULTIPLIER = SERVER_BUILDER
            .comment("Множитель урона топоров (0.4 = -60%)")
            .defineInRange("axeDamageMultiplier", 0.4, 0.01, 1.0);

    // Creative Limit
    public static final ModConfigSpec.IntValue CREATIVE_LIMIT_MAX_GRANTS = SERVER_BUILDER
            .comment("Максимальное количество выборок предметов из Creative Menu для ограниченного игрока (по умолчанию 5)")
            .defineInRange("creativeLimitMaxGrants", 5, 0, 100000);

    public static final ModConfigSpec.DoubleValue CREATIVE_LIMIT_BONUS_HEALTH = SERVER_BUILDER
            .comment("Бонус к максимальному здоровью ограниченного игрока в Creative (по умолчанию 20.0: 20 HP базовых + 20 = 40 HP, 20 сердец)")
            .translation("examplemod.configuration.creativeLimitBonusHealth")
            .defineInRange("creativeLimitBonusHealth", 20.0, 0.0, 1024.0);

    public static final ModConfigSpec.IntValue CREATIVE_LIMIT_SURVIVAL_LIVES = SERVER_BUILDER
            .comment("Сколько жизней Limited Lives получает ограниченный игрок при автоматическом переходе в Survival (по умолчанию 1)")
            .translation("examplemod.configuration.creativeLimitSurvivalLives")
            .defineInRange("creativeLimitSurvivalLives", 1, 1, 1000);

    // Limited Lives
    public static final ModConfigSpec.BooleanValue LIVES_ENABLED = SERVER_BUILDER
            .comment("Включить систему жизней Limited Lives (по умолчанию true)")
            .translation("examplemod.configuration.livesEnabled")
            .define("livesEnabled", true);

    public static final ModConfigSpec.IntValue LIVES_START = SERVER_BUILDER
            .comment("Начальное количество жизней нового игрока — оставшийся запас (по умолчанию 7; не меньше 1 и не больше максимума)")
            .translation("examplemod.configuration.livesStart")
            .defineInRange("livesStart", 7, 1, 1000);

    public static final ModConfigSpec.IntValue LIVES_MAX = SERVER_BUILDER
            .comment("Максимальное количество жизней (по умолчанию 7). Команда /livesri setmax меняет его до /livesri resetmax")
            .translation("examplemod.configuration.livesMax")
            .defineInRange("livesMax", 7, 1, 1000);

    public static final ModConfigSpec.IntValue LIVES_GHOST_SECONDS = SERVER_BUILDER
            .comment("Продолжительность состояния призрака в реальных секундах (по умолчанию 1800 = 30 минут)")
            .translation("examplemod.configuration.livesGhostSeconds")
            .defineInRange("livesGhostSeconds", 1800, 1, 31_536_000);

    public static final ModConfigSpec.IntValue LIVES_AFTER_GHOST = SERVER_BUILDER
            .comment("Жизни после выхода из призрака: 0 = полный максимум игрока (по умолчанию), иначе указанное число (не выше максимума игрока)")
            .translation("examplemod.configuration.livesAfterGhost")
            .defineInRange("livesAfterGhost", 0, 0, 1000);

    public static final ModConfigSpec.BooleanValue LIVES_GHOST_INVISIBLE = SERVER_BUILDER
            .comment("Призрак невидим для других игроков (через механику Vanish) (по умолчанию true)")
            .translation("examplemod.configuration.livesGhostInvisible")
            .define("livesGhostInvisible", true);

    public static final ModConfigSpec.BooleanValue LIVES_GHOST_MOBS_IGNORE = SERVER_BUILDER
            .comment("Мобы не замечают призрака и не выбирают его целью (по умолчанию true)")
            .translation("examplemod.configuration.livesGhostMobsIgnore")
            .define("livesGhostMobsIgnore", true);

    public static final ModConfigSpec.BooleanValue LIVES_GHOST_STASH_INVENTORY = SERVER_BUILDER
            .comment("Временно изымать вещи игрока при переходе в призрака и возвращать после (по умолчанию true)")
            .translation("examplemod.configuration.livesGhostStashInventory")
            .define("livesGhostStashInventory", true);

    public static final ModConfigSpec.BooleanValue LIVES_GHOST_BLOCK_PICKUP = SERVER_BUILDER
            .comment("Запретить призраку подбирать предметы (по умолчанию true)")
            .translation("examplemod.configuration.livesGhostBlockPickup")
            .define("livesGhostBlockPickup", true);

    // Железный комплект брони
    public static final ModConfigSpec.DoubleValue IRON_WEAR_THRESHOLD = SERVER_BUILDER
            .comment("Бонус 3/4 железной брони: доля потерянной прочности части брони, с которой бонус начинает работать (по умолчанию 0.5 = 50%)")
            .translation("examplemod.configuration.ironWearThreshold")
            .defineInRange("ironWearThreshold", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue IRON_WEAR_SAVING = SERVER_BUILDER
            .comment("Бонус 3/4 железной брони: на какую долю уменьшается износ после порога (по умолчанию 0.25 = 25%)")
            .translation("examplemod.configuration.ironWearSaving")
            .defineInRange("ironWearSaving", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue IRON_NEIGHBOR_RADIUS = SERVER_BUILDER
            .comment("Бонус 4/4 железной брони: радиус поиска соседей в полном железном комплекте, блоков (по умолчанию 8)")
            .translation("examplemod.configuration.ironNeighborRadius")
            .defineInRange("ironNeighborRadius", 8.0, 1.0, 128.0);

    public static final ModConfigSpec.DoubleValue IRON_ARMOR_PER_NEIGHBOR = SERVER_BUILDER
            .comment("Бонус 4/4 железной брони: броня за каждого соседа (по умолчанию 1.0)")
            .translation("examplemod.configuration.ironArmorPerNeighbor")
            .defineInRange("ironArmorPerNeighbor", 1.0, 0.0, 20.0);

    public static final ModConfigSpec.DoubleValue IRON_ARMOR_MAX = SERVER_BUILDER
            .comment("Бонус 4/4 железной брони: максимальная добавка к броне (по умолчанию 3.0)")
            .translation("examplemod.configuration.ironArmorMax")
            .defineInRange("ironArmorMax", 3.0, 0.0, 20.0);

    // Минералы при смерти
    public static final ModConfigSpec.IntValue MINERAL_DEATH_DROP_PERCENT = SERVER_BUILDER
            .comment("Доля минералов (руды, слитки, самоцветы и др. из тега examplemod:mineral_drops), которая выпадает при смерти игрока, в процентах (по умолчанию 25; 0 = выключено)")
            .translation("examplemod.configuration.mineralDeathDropPercent")
            .defineInRange("mineralDeathDropPercent", 25, 0, 100);

    // Предметы разведки и криминалистики
    public static final ModConfigSpec.IntValue TRACKERTTLSECONDS = SERVER_BUILDER
            .comment("Порошок следопыта: время хранения следов, секунд (по умолчанию 600 = 10 минут)")
            .translation("examplemod.configuration.trackerTtlSeconds")
            .defineInRange("trackerTtlSeconds", 600, 10, 86400);

    public static final ModConfigSpec.IntValue TRACKERSAMPLEINTERVALTICKS = SERVER_BUILDER
            .comment("Порошок следопыта: как часто проверяются перемещения игроков, тиков (по умолчанию 20 = 1 секунда)")
            .translation("examplemod.configuration.trackerSampleIntervalTicks")
            .defineInRange("trackerSampleIntervalTicks", 20, 5, 1200);

    public static final ModConfigSpec.DoubleValue TRACKERMINDISTANCE = SERVER_BUILDER
            .comment("Порошок следопыта: минимальное смещение для новой точки следа, блоков (по умолчанию 0.75)")
            .translation("examplemod.configuration.trackerMinDistance")
            .defineInRange("trackerMinDistance", 0.75, 0.1, 16.0);

    public static final ModConfigSpec.IntValue TRACKERRADIUS = SERVER_BUILDER
            .comment("Порошок следопыта: радиус показа следов вокруг игрока, блоков (по умолчанию 32)")
            .translation("examplemod.configuration.trackerRadius")
            .defineInRange("trackerRadius", 32, 4, 128);

    public static final ModConfigSpec.IntValue TRACKERMAXPOINTS = SERVER_BUILDER
            .comment("Порошок следопыта: максимум точек следа на одного игрока (по умолчанию 600)")
            .translation("examplemod.configuration.trackerMaxPoints")
            .defineInRange("trackerMaxPoints", 600, 20, 6000);

    public static final ModConfigSpec.IntValue TRACKERMAXPARTICLES = SERVER_BUILDER
            .comment("Порошок следопыта: максимум частиц за одно применение (по умолчанию 300)")
            .translation("examplemod.configuration.trackerMaxParticles")
            .defineInRange("trackerMaxParticles", 300, 20, 2000);

    public static final ModConfigSpec.IntValue FINGERPRINTTTLSECONDS = SERVER_BUILDER
            .comment("Порошок-проявитель: время хранения событий, секунд (по умолчанию 600 = 10 минут)")
            .translation("examplemod.configuration.fingerprintTtlSeconds")
            .defineInRange("fingerprintTtlSeconds", 600, 10, 86400);

    public static final ModConfigSpec.IntValue FINGERPRINTMAXPERBLOCK = SERVER_BUILDER
            .comment("Порошок-проявитель: максимум событий на один блок (по умолчанию 50)")
            .translation("examplemod.configuration.fingerprintMaxPerBlock")
            .defineInRange("fingerprintMaxPerBlock", 50, 5, 1000);

    public static final ModConfigSpec.IntValue FINGERPRINTMAXTOTAL = SERVER_BUILDER
            .comment("Порошок-проявитель: общий лимит событий на сервере (по умолчанию 20000)")
            .translation("examplemod.configuration.fingerprintMaxTotal")
            .defineInRange("fingerprintMaxTotal", 20000, 100, 1000000);

    public static final ModConfigSpec.DoubleValue REVELATIONRADIUS = SERVER_BUILDER
            .comment("Порошок разоблачения: радиус облака, блоков (по умолчанию 5)")
            .translation("examplemod.configuration.revelationRadius")
            .defineInRange("revelationRadius", 5.0, 1.0, 32.0);

    public static final ModConfigSpec.IntValue REVELATIONCLOUDSECONDS = SERVER_BUILDER
            .comment("Порошок разоблачения: время существования облака, секунд (по умолчанию 3)")
            .translation("examplemod.configuration.revelationCloudSeconds")
            .defineInRange("revelationCloudSeconds", 3, 1, 60);

    public static final ModConfigSpec.IntValue REVELATIONGLOWSECONDS = SERVER_BUILDER
            .comment("Порошок разоблачения: длительность свечения обнаруженного игрока в ванише, секунд (по умолчанию 10)")
            .translation("examplemod.configuration.revelationGlowSeconds")
            .defineInRange("revelationGlowSeconds", 10, 1, 300);

    // Коррозионная мазь
    public static final ModConfigSpec.IntValue CORROSION_OINTMENT_DELAY_TICKS = SERVER_BUILDER
            .comment("Задержка превращения Bedrock в Shattered Bedrock в тиках игрового времени. ТЕСТОВОЕ значение 200 (10 секунд); боевое: 120000 (5 игровых дней)")
            .translation("examplemod.configuration.corrosionOintmentDelayTicks")
            .defineInRange("corrosionOintmentDelayTicks", 200, 1, 2_000_000_000);

    // TagRi gentle config
    public static final ModConfigSpec.IntValue GENTLE_DEFAULT_USES = SERVER_BUILDER
            .comment("Количество использований по умолчанию для gentle-тегов (по умолчанию 3)")
            .defineInRange("gentleDefaultUses", 3, 1, 100);

    public static final ModConfigSpec.BooleanValue GENTLE_ENABLE_DEATH_DROP = SERVER_BUILDER
            .comment("Разрешить выпад deathdrop при смерти (по умолчанию true)")
            .define("gentleEnableDeathDrop", true);

    static final ModConfigSpec SERVER_SPEC = SERVER_BUILDER.build();

    // === КЛИЕНТСКАЯ КОНФИГУРАЦИЯ ===
    private static final ModConfigSpec.Builder CLIENT_BUILDER = new ModConfigSpec.Builder();

    // HUD (раздел 1)
    public static final ModConfigSpec.IntValue HUD_X = CLIENT_BUILDER
            .comment("Позиция HUD веса по X (от правого края экрана)")
            .defineInRange("hudX", 10, 0, 5000);

    public static final ModConfigSpec.IntValue HUD_Y = CLIENT_BUILDER
            .comment("Позиция HUD веса по Y (от верхнего края экрана)")
            .defineInRange("hudY", 10, 0, 5000);

    public static final ModConfigSpec.DoubleValue HUD_SCALE = CLIENT_BUILDER
            .comment("Масштаб HUD веса (1.0 = 100%)")
            .defineInRange("hudScale", 1.0, 0.25, 4.0);

    static final ModConfigSpec CLIENT_SPEC = CLIENT_BUILDER.build();
}