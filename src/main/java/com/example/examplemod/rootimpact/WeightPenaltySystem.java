package com.example.examplemod.rootimpact;

import com.example.examplemod.ExampleMod;
import com.example.examplemod.RootImpactConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Система штрафов от веса. Идея: вес должен ощущаться, но не раздражать — игрок не должен таскать
 * сотни стаков блоков, а для больших объёмов использовать караваны, сундуки и шалкеры.
 * <p>
 * Ступени (порог = доля от maxWeight, значения берутся из конфига):
 * <pre>
 * Ступень 0 (до thresholdSprint, 41%)  — без штрафов
 * Ступень 1 (от 41%)  — спринт тратит больше голода
 * Ступень 2 (от 66%)  — Slowness II, спринт ещё дороже, падать больнее (безопасная высота 3 -> 2), нельзя летать на элитрах
 * Ступень 3 (от 81%)  — Slowness III, дорогой спринт, безопасная высота 3 -> 1, нельзя летать на элитрах
 * Ступень 4 (от 96%)  — Slowness IV + Mining Fatigue II, безопасная высота 1, урон от падения x1.5, нельзя летать на элитрах
 * </pre>
 * Прежний «запрет спринта» не работал (клиент возвращал спринт сразу после сброса на сервере) и заменён
 * повышенным расходом голода. Все значения собраны в константах ниже, чтобы их было легко подкрутить.
 * <p>
 * Эффекты и атрибуты обновляются раз в секунду; расход голода и запрет элитр проверяются каждый тик.
 */
public class WeightPenaltySystem {

    /** Как часто вес пересчитывается принудительно (тики). */
    private static final int REFRESH_TICKS = 10;

    /** Интервал применения эффектов/атрибутов в тактах (20 тиков = 1 секунда) */
    private static final int APPLY_INTERVAL_TICKS = 20;

    /** Дополнительная усталость (exhaustion) за тик спринта по ступеням 0..4. Ваниль: ~0.028/тик. */
    private static final float[] SPRINT_EXHAUSTION = {0.0F, 0.012F, 0.024F, 0.036F, 0.048F};

    /** Изменение безопасной высоты падения по ступеням 0..4 (ваниль 3.0). */
    private static final double[] SAFE_FALL_DELTA = {0.0, 0.0, -1.0, -2.0, -2.0};

    /** Добавка к множителю урона от падения по ступеням 0..4 (ваниль 1.0). */
    private static final double[] FALL_DAMAGE_DELTA = {0.0, 0.0, 0.0, 0.0, 0.5};

    /** С какой ступени запрещены элитры. */
    private static final int ELYTRA_BLOCK_TIER = 2;

    /** Как часто показывать сообщение о запрете элитр (в тиках). */
    private static final long ELYTRA_MESSAGE_COOLDOWN_TICKS = 40L;

    private static final ResourceLocation SAFE_FALL_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "weight_safe_fall");
    private static final ResourceLocation FALL_DAMAGE_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "weight_fall_damage");

    /** Счётчик тактов для каждого UUID игрока. */
    private static final Map<UUID, Integer> TICK_COUNTERS = new ConcurrentHashMap<>();
    /** Время последнего сообщения о запрете элитр. */
    private static final Map<UUID, Long> LAST_ELYTRA_MESSAGE = new ConcurrentHashMap<>();

    private static final Holder<MobEffect> SLOWNESS = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse("minecraft:slowness")).orElseThrow();
    private static final Holder<MobEffect> DIG_SLOWDOWN = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse("minecraft:mining_fatigue")).orElseThrow();

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;

        UUID uuid = player.getUUID();
        boolean exempt = player.isCreative() || player.isSpectator();

        int tier = exempt ? 0 : getTier(player);

        // Каждый тик: дополнительный расход голода при спринте и запрет полёта на элитрах
        if (tier > 0 && player.isSprinting()) {
            player.causeFoodExhaustion(SPRINT_EXHAUSTION[tier]);
        }
        boolean severeMovementPenalty = !exempt && tier >= ELYTRA_BLOCK_TIER;
        if (severeMovementPenalty && player instanceof ServerPlayer serverPlayer) {
            com.example.examplemod.rootimpact.compat.avatar.AvatarMovementRestriction.stopActiveMovement(serverPlayer);
        }
        if (severeMovementPenalty && player.isFallFlying()) {
            player.stopFallFlying();
            notifyElytraBlocked(player);
        }

        // Раз в секунду: эффекты и атрибуты
        // Страховка: вес пересчитывается раз в REFRESH_TICKS независимо от событий (крафт, команды, воронки и т.д.),
        // поэтому любой способ получить предмет не обходит ограничения
        if (player.tickCount % REFRESH_TICKS == 0) {
            PlayerWeightHandler.markDirty(player);
        }

        int counter = TICK_COUNTERS.getOrDefault(uuid, 0) + 1;
        if (counter < APPLY_INTERVAL_TICKS) {
            TICK_COUNTERS.put(uuid, counter);
            return;
        }
        TICK_COUNTERS.put(uuid, 0);

        applyAttributePenalties(player, tier);
        if (!exempt) {
            applyEffectPenalties(player, tier);
        }
    }

    /**
     * Немедленно пересчитывает вес игрока и применяет штрафы (не дожидаясь секундного цикла).
     * Вызывается сразу после подбора/выбрасывания предметов — так ограничения нельзя обойти подбором.
     * Пересчёт идёт по фактическому содержимому инвентаря, поэтому частичный подбор стака учитывается автоматически.
     */
    public static void refresh(Player player) {
        if (player.level().isClientSide) return;
        PlayerWeightHandler.markDirty(player);
        boolean exempt = player.isCreative() || player.isSpectator();
        int tier = exempt ? 0 : getTier(player);
        applyAttributePenalties(player, tier);
        if (!exempt && tier >= ELYTRA_BLOCK_TIER && player instanceof ServerPlayer serverPlayer) {
            com.example.examplemod.rootimpact.compat.avatar.AvatarMovementRestriction.stopActiveMovement(serverPlayer);
        }
        if (!exempt) {
            applyEffectPenalties(player, tier);
        }
        TICK_COUNTERS.put(player.getUUID(), 0);
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        TICK_COUNTERS.remove(uuid);
        LAST_ELYTRA_MESSAGE.remove(uuid);
    }

    /** Текущая ступень нагрузки игрока (0..4) по доле веса от maxWeight. */
    public static int getTier(Player player) {
        double ratio = PlayerWeightHandler.getCachedWeight(player) / WeightLimits.getMaxWeight(player);
        if (ratio >= RootImpactConfig.THRESHOLD_SLOWNESS_3.getAsDouble()) return 4;
        if (ratio >= RootImpactConfig.THRESHOLD_SLOWNESS_2.getAsDouble()) return 3;
        if (ratio >= RootImpactConfig.THRESHOLD_SLOWNESS_1.getAsDouble()) return 2;
        if (ratio >= RootImpactConfig.THRESHOLD_SPRINT.getAsDouble()) return 1;
        return 0;
    }

    /** Uses the same configured Tier II threshold as the Elytra restriction. */
    public static boolean isMovementRestricted(Player player) {
        return player != null && !player.isCreative() && !player.isSpectator()
                && getTier(player) >= ELYTRA_BLOCK_TIER;
    }

    private static void applyEffectPenalties(Player player, int tier) {
        switch (tier) {
            case 0, 1 -> clearEffects(player);
            case 2 -> applyEffect(player, SLOWNESS, 1);
            case 3 -> applyEffect(player, SLOWNESS, 2);
            default -> {
                applyEffect(player, SLOWNESS, 3);
                applyEffect(player, DIG_SLOWDOWN, 1);
            }
        }
    }

    private static void applyAttributePenalties(Player player, int tier) {
        setModifier(player, Attributes.SAFE_FALL_DISTANCE, SAFE_FALL_MODIFIER_ID, SAFE_FALL_DELTA[tier]);
        setModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, FALL_DAMAGE_MODIFIER_ID, FALL_DAMAGE_DELTA[tier]);
    }

    /**
     * Устанавливает временный (не сохраняемый) модификатор атрибута; нулевое значение снимает модификатор.
     */
    private static void setModifier(Player player, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;

        AttributeModifier existing = instance.getModifier(id);
        if (existing != null) {
            if (existing.amount() == amount) return;
            instance.removeModifier(id);
        }
        if (amount != 0.0) {
            instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    /**
     * Применяет эффект к игроку, если его ещё нет или уровень/длительность не совпадают.
     *
     * @param amplifier уровень эффекта (0 = I, 1 = II, ...)
     */
    private static void applyEffect(Player player, Holder<MobEffect> effectHolder, int amplifier) {
        MobEffectInstance current = player.getEffect(effectHolder);
        if (current != null && current.getAmplifier() == amplifier && current.getDuration() > 100) {
            return;
        }
        player.addEffect(new MobEffectInstance(effectHolder, 120, amplifier, false, false, false));
    }

    /** Снимает штрафные эффекты (Slowness и Mining Fatigue). */
    private static void clearEffects(Player player) {
        player.removeEffect(SLOWNESS);
        player.removeEffect(DIG_SLOWDOWN);
    }

    private static void notifyElytraBlocked(Player player) {
        long now = player.level().getGameTime();
        Long last = LAST_ELYTRA_MESSAGE.get(player.getUUID());
        if (last != null && now - last < ELYTRA_MESSAGE_COOLDOWN_TICKS) return;
        LAST_ELYTRA_MESSAGE.put(player.getUUID(), now);
        player.displayClientMessage(Component.literal("Слишком тяжело для полёта на элитрах"), true);
    }
}
