package com.example.examplemod.rootimpact.armor;

import com.example.examplemod.ExampleMod;
import com.example.examplemod.RootImpactConfig;
import com.example.examplemod.rootimpact.PlayerDataKeys;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Комплектные бонусы брони (3/4 и 4/4). Весовые проценты кожи считает {@link #weightLimitPercent}.
 *
 * <pre>
 * Кожа      3/4: лимит веса +15%            4/4: лимит веса +25% (вместо +15%), безопасная высота падения +2
 * Кольчуга  3/4: урон от стрел/трезубцев -15%   4/4: + первый удар после 10 с без урона слабее на 30%
 * Железо    3/4: после потери половины прочности износ части брони на 25% меньше   4/4: + 1 броня за каждого игрока в полном железе в радиусе 8 (макс. +3)
 * Золото    3/4: +25% опыта                  4/4: + пиглины (включая брутальных) не нападают
 * Алмаз     3/4: при здоровье <=30% Resistance II на 10 с (перезарядка 120 с)   4/4: + 4 сердца
 * Незерит   3/4: полное сопротивление отбрасыванию   4/4: + урон от взрывов -30%
 * </pre>
 * Групповой бонус одинаковой экипировки — {@link GroupUnityHandler}.
 * Все эффекты считаются на сервере; атрибуты — временные модификаторы с постоянными id (без накопления).
 */
public class ArmorSetBonusHandler {

    // ---- параметры ----
    public static final double LEATHER_WEIGHT_3 = 0.15D;
    public static final double LEATHER_WEIGHT_4 = 0.25D;
    private static final double LEATHER_FALL_BONUS = 2.0D;
    private static final float CHAIN_PROJECTILE_MULTIPLIER = 0.85F;
    private static final float CHAIN_AMBUSH_MULTIPLIER = 0.70F;
    private static final long CHAIN_AMBUSH_QUIET_TICKS = 200L;
    private static final double GOLD_XP_MULTIPLIER = 1.25D;
    private static final float DIAMOND_HEALTH_THRESHOLD = 0.30F;
    private static final int DIAMOND_EFFECT_TICKS = 200;       // ровно 10 секунд
    private static final long DIAMOND_COOLDOWN_TICKS = 2400L;  // 120 секунд
    private static final double DIAMOND_HEALTH_BONUS = 8.0D;   // +4 сердца (+2 HP за каждый из 4 элементов)
    private static final double NETHERITE_KNOCKBACK = 1.0D;
    private static final float NETHERITE_EXPLOSION_MULTIPLIER = 0.70F;

    private static final int ATTRIBUTE_INTERVAL = 5;
    private static final int PIGLIN_INTERVAL = 10;

    // ---- идентификаторы модификаторов ----
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, path);
    }
    private static final ResourceLocation LEATHER_FALL_ID = id("set_leather_fall");
    private static final ResourceLocation IRON_NEIGHBORS_ID = id("set_iron_neighbors");
    private static final ResourceLocation DIAMOND_HP_ID = id("set_diamond_health");
    private static final ResourceLocation NETHERITE_KB_ID = id("set_netherite_knockback");

    // ---- состояние (только память сервера) ----
    private final Map<UUID, Long> lastDamageTick = new ConcurrentHashMap<>();

    /** Бонус к лимиту веса от комплектов в долях (0.15 = +15%). Единая процентная система. */
    public static double weightLimitPercent(LivingEntity entity) {
        int leather = ArmorSet.LEATHER.tier(entity);
        if (leather >= 4) return LEATHER_WEIGHT_4;
        if (leather == 3) return LEATHER_WEIGHT_3;
        return 0.0D;
    }

    // =====================================================================
    // Атрибуты и пиглины (раз в несколько тиков, сервер)
    // =====================================================================

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % ATTRIBUTE_INTERVAL != 0) return;

        int leather = ArmorSet.LEATHER.tier(player);
        int iron = ArmorSet.IRON.tier(player);
        int gold = ArmorSet.GOLD.tier(player);
        int diamond = ArmorSet.DIAMOND.tier(player);
        int netherite = ArmorSet.NETHERITE.tier(player);

        Modifiers.set(player, Attributes.SAFE_FALL_DISTANCE, LEATHER_FALL_ID, leather >= 4 ? LEATHER_FALL_BONUS : 0.0D);
        Modifiers.set(player, Attributes.KNOCKBACK_RESISTANCE, NETHERITE_KB_ID, netherite >= 3 ? NETHERITE_KNOCKBACK : 0.0D);
        Modifiers.set(player, Attributes.MAX_HEALTH, DIAMOND_HP_ID, diamond >= 4 ? DIAMOND_HEALTH_BONUS : 0.0D);

        // Железо 4/4: +броня за каждого другого игрока в полном железном комплекте поблизости
        Modifiers.set(player, Attributes.ARMOR, IRON_NEIGHBORS_ID, iron >= 4 ? ironNeighborBonus(player) : 0.0D);

        // Золото 4/4: подстраховка — убираем цель у пиглинов, которые уже выбрали игрока
        if (gold >= 4 && player.tickCount % PIGLIN_INTERVAL == 0) {
            releasePiglins(player);
        }
    }

    /**
     * Бонус брони железного комплекта 4/4: число ДРУГИХ игроков в полном железном комплекте в радиусе
     * (трёхмерное расстояние, тот же мир) x броня за соседа, не больше максимума. Каждый игрок считается один раз.
     */
    private static double ironNeighborBonus(ServerPlayer player) {
        double radius = RootImpactConfig.IRON_NEIGHBOR_RADIUS.get();
        double radiusSq = radius * radius;
        int neighbors = 0;
        for (ServerPlayer other : player.serverLevel().getEntitiesOfClass(
                ServerPlayer.class, player.getBoundingBox().inflate(radius))) {
            if (other == player || !other.isAlive()) continue;
            if (other.distanceToSqr(player) > radiusSq) continue;
            if (ArmorSet.IRON.tier(other) >= 4) neighbors++;
        }
        return Math.min(neighbors * RootImpactConfig.IRON_ARMOR_PER_NEIGHBOR.get(), RootImpactConfig.IRON_ARMOR_MAX.get());
    }

    private static void releasePiglins(ServerPlayer player) {
        for (AbstractPiglin piglin : player.serverLevel().getEntitiesOfClass(
                AbstractPiglin.class, player.getBoundingBox().inflate(24.0D))) {
            if (piglin.getTarget() == player) {
                piglin.setTarget(null);
            }
            Brain<?> brain = piglin.getBrain();
            if (brain.getMemory(MemoryModuleType.ATTACK_TARGET).filter(target -> target == player).isPresent()) {
                brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
            if (brain.getMemory(MemoryModuleType.ANGRY_AT).filter(uuid -> uuid.equals(player.getUUID())).isPresent()) {
                brain.eraseMemory(MemoryModuleType.ANGRY_AT);
            }
        }
    }

    /** Золото 4/4: пиглины (в том числе брутальные) не выбирают игрока целью. */
    @SubscribeEvent
    public void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof AbstractPiglin)) return;
        if (newTarget(event) instanceof Player player && ArmorSet.GOLD.tier(player) >= 4) {
            event.setCanceled(true);
        }
    }

    /**
     * Цель, которую моб собирается взять. Название геттера отличается между сборками NeoForge
     * ({@code getNewAboutToBeSetTarget} / {@code getNewTarget}), поэтому вызывается через рефлексию с кэшем.
     */
    private static final java.lang.reflect.Method NEW_TARGET_GETTER = findNewTargetGetter();

    private static java.lang.reflect.Method findNewTargetGetter() {
        for (String name : new String[]{"getNewAboutToBeSetTarget", "getNewTarget"}) {
            try {
                return LivingChangeTargetEvent.class.getMethod(name);
            } catch (NoSuchMethodException ignored) {
                // пробуем следующее название
            }
        }
        ExampleMod.LOGGER.warn("Root Impact: LivingChangeTargetEvent не содержит известного геттера цели; "
                + "бонус золота работает только через периодическую очистку целей пиглинов.");
        return null;
    }

    private static LivingEntity newTarget(LivingChangeTargetEvent event) {
        if (NEW_TARGET_GETTER == null) return null;
        try {
            return (LivingEntity) NEW_TARGET_GETTER.invoke(event);
        } catch (ReflectiveOperationException | ClassCastException e) {
            return null;
        }
    }

    // =====================================================================
    // Входящий урон: кольчуга и незерит
    // =====================================================================

    @SubscribeEvent
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        float amount = event.getAmount();
        if (amount <= 0.0F) return;

        DamageSource source = event.getSource();
        float multiplier = 1.0F;

        int chain = ArmorSet.CHAINMAIL.tier(player);
        if (chain >= 3 && source.getDirectEntity() instanceof AbstractArrow) {
            multiplier *= CHAIN_PROJECTILE_MULTIPLIER; // стрелы и трезубцы (трезубец — тоже AbstractArrow)
        }

        long now = player.level().getGameTime();
        if (chain >= 4) {
            Long last = lastDamageTick.get(player.getUUID());
            if (last == null || now - last >= CHAIN_AMBUSH_QUIET_TICKS) {
                multiplier *= CHAIN_AMBUSH_MULTIPLIER;
            }
        }
        // время последнего урона фиксируем всегда: «первый удар» — после 10 секунд без урона
        lastDamageTick.put(player.getUUID(), now);

        // Только урон от взрывов, а не весь входящий урон
        if (ArmorSet.NETHERITE.tier(player) >= 4 && source.is(DamageTypeTags.IS_EXPLOSION)) {
            multiplier *= NETHERITE_EXPLOSION_MULTIPLIER;
        }

        if (multiplier != 1.0F) {
            event.setAmount(amount * multiplier);
        }
    }

    // =====================================================================
    // Алмаз 3/4: Resistance II при низком здоровье
    // =====================================================================

    @SubscribeEvent
    public void onDamageApplied(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (ArmorSet.DIAMOND.tier(player) < 3) return;
        if (!player.isAlive() || player.getHealth() > player.getMaxHealth() * DIAMOND_HEALTH_THRESHOLD) return;

        long now = player.level().getGameTime();
        long readyAt = player.getPersistentData().getLong(PlayerDataKeys.DIAMOND_READY_AT);
        if (now < readyAt) return; // перезарядка (хранится на сервере у каждого игрока отдельно)

        // addEffect сам не перезаписывает более сильный/долгий эффект и не суммирует уровни
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, DIAMOND_EFFECT_TICKS, 1, false, true, true));
        player.getPersistentData().putLong(PlayerDataKeys.DIAMOND_READY_AT, now + DIAMOND_COOLDOWN_TICKS);
    }

    // =====================================================================
    // Золото 3/4: +25% опыта
    // =====================================================================

    @SubscribeEvent
    public void onXpChange(PlayerXpEvent.XpChange event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int amount = event.getAmount();
        if (amount <= 0 || ArmorSet.GOLD.tier(player) < 3) return;

        double boosted = amount * GOLD_XP_MULTIPLIER;
        int result = (int) boosted;
        if (player.getRandom().nextDouble() < boosted - result) {
            result++; // случайное округление: в среднем ровно +25% даже для маленьких порций
        }
        event.setAmount(result);
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        lastDamageTick.remove(uuid);
        IronArmorWear.forget(uuid);
    }

    // =====================================================================
    // Динамические описания: показываются только для реально носимого порога
    // =====================================================================

    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        ArmorSet set = ArmorSet.of(event.getItemStack().getItem());
        if (set == null) return;
        Player player = event.getEntity();
        if (player == null) return;

        int tier = set.tier(player);
        if (tier < 3) return; // меньше трёх элементов — комплектных бонусов в описании нет

        List<Component> tooltip = event.getToolTip();
        tooltip.add(Component.literal("Комплект " + set.genitive() + " (" + tier + "/4):")
                .withStyle(ChatFormatting.GOLD));
        for (String line : describe(set, tier)) {
            tooltip.add(Component.literal(" " + line).withStyle(ChatFormatting.GRAY));
        }
    }

    private static double cfg(net.neoforged.neoforge.common.ModConfigSpec.DoubleValue value, double fallback) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return fallback; // конфиг ещё не загружен
        }
    }

    private static String ironWearText() {
        double threshold = cfg(RootImpactConfig.IRON_WEAR_THRESHOLD, 0.5D);
        double saving = cfg(RootImpactConfig.IRON_WEAR_SAVING, 0.25D);
        String lost = threshold == 0.5D ? "половины" : Math.round(threshold * 100) + "%";
        return "После потери " + lost + " прочности железная броня изнашивается на "
                + Math.round(saving * 100) + "% медленнее";
    }

    private static String ironNeighborText() {
        double per = cfg(RootImpactConfig.IRON_ARMOR_PER_NEIGHBOR, 1.0D);
        double max = cfg(RootImpactConfig.IRON_ARMOR_MAX, 3.0D);
        double radius = cfg(RootImpactConfig.IRON_NEIGHBOR_RADIUS, 8.0D);
        return "+" + trim(per) + " к броне за каждого игрока в полном железном комплекте в радиусе "
                + trim(radius) + " блоков (максимум +" + trim(max) + ")";
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    /** Строки описания бонусов именно для активного порога (при 4/4 — полное описание комплекта). */
    static List<String> describe(ArmorSet set, int tier) {
        boolean full = tier >= 4;
        return switch (set) {
            case LEATHER -> full
                    ? List.of("Лимит веса +25%", "Безопасная высота падения +2 блока")
                    : List.of("Лимит веса +15%");
            case CHAINMAIL -> full
                    ? List.of("Урон от стрел и трезубцев -15%", "Первый удар после 10 с без урона слабее на 30%")
                    : List.of("Урон от стрел и трезубцев -15%");
            case IRON -> full
                    ? List.of(ironWearText(), ironNeighborText())
                    : List.of(ironWearText());
            case GOLD -> full
                    ? List.of("Опыт +25%", "Пиглины, включая брутальных, не нападают")
                    : List.of("Опыт +25%");
            case DIAMOND -> full
                    ? List.of("При здоровье не выше 30%: Сопротивление II на 10 с (перезарядка 120 с)", "+4 сердца")
                    : List.of("При здоровье не выше 30%: Сопротивление II на 10 с (перезарядка 120 с)");
            case NETHERITE -> full
                    ? List.of("Полная защита от отбрасывания", "Урон от взрывов -30%")
                    : List.of("Полная защита от отбрасывания");
        };
    }
}
