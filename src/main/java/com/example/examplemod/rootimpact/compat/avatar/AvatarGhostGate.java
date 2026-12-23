package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import com.example.examplemod.rootimpact.lives.LivesService;
import com.example.examplemod.rootimpact.lives.LivesState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.Set;

/**
 * Полный запрет способностей Avatar: Bending Arts для призрака Limited Lives (серверная защита).
 * <p>
 * <b>Состояние</b> — только {@link LivesState#isGhost} при {@link LivesService#enabled()} (отдельного флага нет), см.
 * {@link #state}. Три исхода: {@code ALLOWED} (Lives выключен или игрок жив), {@code GHOST}, {@code UNKNOWN} (состояние не
 * удалось определить). Для ВЫПОЛНЕНИЯ способностей Avatar {@code UNKNOWN} трактуется как запрет (fail-closed, с логом не чаще
 * раза в минуту); на остальной геймплей (урон, команды, тик) {@code UNKNOWN} не влияет.
 * <p>
 * <b>Слои:</b>
 * <ol>
 *   <li>Активация — миксины на единственные точки входа Avatar: {@code BendingManager.tryStart} (единственный
 *       {@code createAction}/{@code begin()}), {@code handleMartialInput}, {@code Glider.gust}, приёмник BisonOrder;
 *       пассивки — {@code ElementPassives.tick}, {@code ChiStrength.tick}, {@code WaterBoats.tick}, {@code Watering.canWater}.</li>
 *   <li>Очистка ({@link AvatarGhostCleanup}) — при входе в призрака и периодически: завершение действий, снятие модификаторов
 *       avatarmod, нейтрализация сущностей/отложенных эффектов призрака. Идёт из серверного тика, не из события смерти.</li>
 *   <li>Урон — отмена входящего урона от призрака ({@link Events#onOutgoingDamage}); команды {@code /bending avatar state},
 *       {@code spirit}, {@code bison} от призрака блокируются ({@link Events#onCommand}).</li>
 * </ol>
 * Класс не импортирует {@code com.avatarmod.*}; без Avatar события — no-op.
 */
public final class AvatarGhostGate {

    public enum State { ALLOWED, GHOST, UNKNOWN }

    private static final String MANAGER = "com.avatarmod.bending.BendingManager";
    private static final String CATEGORY = "com.avatarmod.bending.technique.Category";
    private static final String FABRIC_CONTEXT = "net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking$Context";
    /** Подкоманды /bending, исполняющие способности/эффекты в мире: {@code avatar state}, {@code spirit ...}, {@code bison ...}. */
    private static final Set<String> DENIED_ROOT = Set.of("spirit", "bison");

    private record Access(Method interruptAll, Method activeAction, Object[] categories) {
    }

    private static volatile Access access;
    private static volatile boolean accessFailed;
    private static volatile Boolean avatarLoaded;
    private static volatile Method senderMethod;
    private static volatile boolean incompatible;
    private static volatile boolean haltRequested;
    /** Игрок, чьё действие Avatar выполняется прямо сейчас (синхронная область tryStart/tickAction) — атрибуция эффектов. */
    private static final ConcurrentLinkedDeque<UUID> SCOPE = new ConcurrentLinkedDeque<>();
    /** Источник последней команды /bending (живой игрок) на текущий тик; null — консоль/не игрок. */
    private static volatile UUID commandActor;
    private static long lastUnknownLog;
    private static long lastMiscLog;

    private AvatarGhostGate() {
    }

    // ---------------------------------------------------------------- состояние

    /** Явная оценка состояния игрока; никогда не бросает исключений (null-игрок = UNKNOWN). */
    public static State state(ServerPlayer player) {
        return ownerState(player == null ? null : player.getUUID());
    }

    /** Запрещено ли исполнение способностей Avatar: призрак или неизвестное состояние. */
    public static boolean blocks(ServerPlayer player) {
        return state(player) != State.ALLOWED;
    }

    /** Маркер владельца «консоль/не игрок» (явно ALLOWED): отличает известного администратора от НЕИЗВЕСТНОГО владельца. */
    static final UUID CONSOLE = new UUID(0L, 0L);

    /**
     * Единая трёхсостояцная оценка по UUID владельца эффекта: {@code ALLOWED} — Lives выключен, владелец {@link #CONSOLE} или
     * жив; {@code GHOST} — подтверждённый призрак; {@code UNKNOWN} — владелец не установлен (null) или состояние не определилось.
     * {@code UNKNOWN} НЕЛЬЗЯ трактовать как «разрешено» для эффекта, требующего авторизации игрока.
     */
    static State ownerState(UUID owner) {
        try {
            if (!LivesService.enabled()) {
                return State.ALLOWED;
            }
            if (owner == null) {
                logUnknown(new IllegalStateException("владелец эффекта Avatar не установлен"));
                return State.UNKNOWN;
            }
            if (owner.equals(CONSOLE)) {
                return State.ALLOWED;
            }
            return LivesState.isGhost(owner) ? State.GHOST : State.ALLOWED;
        } catch (Throwable t) {
            logUnknown(t);
            return State.UNKNOWN;
        }
    }

    /** Запрещён ли эффект владельца: призрак ИЛИ неизвестное состояние/владелец (fail-closed только для эффекта Avatar). */
    static boolean blocksOwner(UUID owner) {
        return ownerState(owner) != State.ALLOWED;
    }

    private static void logUnknown(Throwable t) {
        long now = System.currentTimeMillis();
        if (now - lastUnknownLog > 60_000L) {
            lastUnknownLog = now;
            ExampleMod.LOGGER.error("Root Impact: не удалось определить владельца/состояние призрака для эффекта Avatar — эффект "
                    + "ЗАПРЕЩЁН (fail-closed). Причина: {}", t.toString());
        }
    }

    // ---- область атрибуции (используется миксинами; только серверный поток, синхронно) ----

    public static void enterScope(ServerPlayer player) {
        if (player != null && SCOPE.size() < 16) {
            SCOPE.addFirst(player.getUUID());
        }
    }

    public static void exitScope() {
        SCOPE.pollFirst();
    }

    static UUID actor() {
        return SCOPE.peekFirst();
    }

    public static void noteImprison(LivingEntity creature) {
        UUID owner = actor();
        if (owner != null && creature != null) {
            AvatarGhostCleanup.recordImprison(creature.getUUID(), owner);
        }
    }

    public static void noteBury(LivingEntity victim) {
        UUID owner = actor();
        if (owner != null && victim != null) {
            AvatarGhostCleanup.recordBury(victim.getUUID(), owner);
        }
    }

    public static void noteStorm() {
        AvatarGhostCleanup.recordStorm(commandActor);
    }

    public static void purgeStorms() {
        AvatarGhostCleanup.purgeStorms();
    }

    /** Достоверно призрак (без fail-closed): для не-способностных частей (урон, команды, очистка). */
    static boolean isGhost(ServerPlayer player) {
        return state(player) == State.GHOST;
    }

    /**
     * Отправитель сетевого пакета Fabric ({@code ServerPlayNetworking.Context.player()}) — запрещён ли пакет. Если отправителя
     * установить нельзя — пакет запрещается (fail-closed, лог раз в минуту); наличие метода проверяет audit при старте.
     */
    public static boolean blocksSender(Object context) {
        try {
            Method m = senderMethod;
            if (m == null) {
                Class<?> type = Class.forName(FABRIC_CONTEXT, false, AvatarGhostGate.class.getClassLoader());
                m = type.getMethod("player");
                senderMethod = m;
            }
            Object sender = context == null ? null : m.invoke(context);
            if (sender instanceof ServerPlayer sp) {
                return blocks(sp);
            }
            if (!LivesService.enabled()) {
                return false;
            }
            logMisc("отправитель пакета BisonOrder не определён", new IllegalStateException(String.valueOf(sender)));
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            logMisc("отправитель пакета BisonOrder не определён", e);
            try {
                return LivesService.enabled();
            } catch (RuntimeException ex) {
                return true;
            }
        }
    }

    private static boolean avatarLoaded() {
        Boolean cached = avatarLoaded;
        if (cached == null) {
            ModList list = ModList.get();
            if (list == null) {
                return false;
            }
            cached = list.isLoaded(AvatarCompat.MOD_ID);
            avatarLoaded = cached;
        }
        return cached;
    }

    private static void logMisc(String what, Throwable t) {
        long now = System.currentTimeMillis();
        if (now - lastMiscLog > 60_000L) {
            lastMiscLog = now;
            ExampleMod.LOGGER.warn("Root Impact: запрет бендинга призраков — {}: {}", what, t.toString());
        }
    }

    // ---------------------------------------------------------------- завершение действий

    /**
     * Завершает действия бендинга штатным {@code interruptAll}. {@code always = false} — только при активном действии
     * (HANDS/MOVEMENT).
     */
    static void terminateActions(ServerPlayer player, boolean always) {
        Access a = access();
        if (a == null) {
            return;
        }
        try {
            if (!always) {
                boolean active = false;
                for (Object category : a.categories()) {
                    if (a.activeAction().invoke(null, player, category) != null) {
                        active = true;
                        break;
                    }
                }
                if (!active) {
                    return;
                }
            }
            a.interruptAll().invoke(null, player);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            logMisc("не удалось завершить действия Avatar у " + player.getGameProfile().getName(), e);
        }
    }

    private static Access access() {
        Access cached = access;
        if (cached != null || accessFailed) {
            return cached;
        }
        synchronized (AvatarGhostGate.class) {
            if (access != null || accessFailed) {
                return access;
            }
            try {
                ClassLoader loader = AvatarGhostGate.class.getClassLoader();
                Class<?> manager = Class.forName(MANAGER, false, loader);
                Class<?> category = Class.forName(CATEGORY, false, loader);
                Object[] constants = category.getEnumConstants();
                if (constants == null || constants.length == 0) {
                    throw new NoSuchFieldException("Category has no constants");
                }
                access = new Access(manager.getMethod("interruptAll", ServerPlayer.class),
                        manager.getMethod("activeAction", ServerPlayer.class, category), constants);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                accessFailed = true;
                if (avatarLoaded()) {
                    ExampleMod.LOGGER.error("Root Impact: запрет бендинга призраков — завершение действий недоступно "
                            + "(структура Avatar не совпала): {}", e.toString());
                }
            }
            return access;
        }
    }

    // ---------------------------------------------------------------- аудит при старте сервера

    /**
     * Итог проверки при старте сервера (только если Avatar установлен): версия; хуки (байткод плагина И слитые обработчики
     * загруженных классов — реальные имена Connector); ВСЕ рефлексивные зависимости очистки ({@link AvatarGhostDependencies}).
     * Если Limited Lives включён, а что-либо не подтверждено — сервер останавливается с причиной (обхода нет: ни флага, ни
     * деградированного режима). При выключенном Lives сообщение — предупреждение; если Lives включат позже, проверка
     * срабатывает в серверном тике.
     */
    public static void audit(MinecraftServer server) {
        if (!avatarLoaded()) {
            return;
        }
        boolean problem = false;
        String version = AvatarCompat.avatarVersion();
        if (!AvatarCompat.versionSupported(version)) {
            problem = true;
            ExampleMod.LOGGER.error("Root Impact: версия Avatar {} не входит в поддерживаемую (0.1.x).", version);
        }
        ClassLoader loader = AvatarGhostGate.class.getClassLoader();
        // Avatar грузит многие классы лениво (пассивки, Healing, AirSphere...); миксин применяется ПРИ ЗАГРУЗКЕ класса и только
        // тогда плагин пишет результат. Поэтому сначала принудительно загружаем (без инициализации) ВСЕ целевые классы и лишь
        // потом читаем результаты — иначе незагруженный класс ложно считается «миксин не применён».
        java.util.Map<String, Class<?>> loaded = new java.util.HashMap<>();
        java.util.Map<String, String> loadFailure = new java.util.HashMap<>();
        for (AvatarGhostVerification.Hook hook : AvatarGhostVerification.HOOKS) {
            if (loaded.containsKey(hook.targetClass()) || loadFailure.containsKey(hook.targetClass())) {
                continue;
            }
            try {
                loaded.put(hook.targetClass(), Class.forName(hook.targetClass(), false, loader));
            } catch (ReflectiveOperationException | LinkageError e) {
                loadFailure.put(hook.targetClass(), e.toString());
            }
        }
        for (AvatarGhostVerification.Hook hook : AvatarGhostVerification.HOOKS) {
            AvatarGhostVerification.Result r = AvatarGhostVerification.get(hook.name());
            boolean bytecode = r != null && r.verified();
            boolean merged = false;
            String why = r == null ? "миксин не применён (результат плагина отсутствует после загрузки класса)" : r.detail();
            try {
                Class<?> target = loaded.get(hook.targetClass());
                if (target == null) {
                    throw new ClassNotFoundException(hook.targetClass() + ": " + loadFailure.get(hook.targetClass()));
                }
                merged = Arrays.stream(target.getDeclaredMethods()).anyMatch(m -> m.getName().contains(hook.handler()));
                if (!merged) {
                    why += "; в загруженном классе нет слитого обработчика " + hook.handler();
                }
            } catch (ReflectiveOperationException | LinkageError e) {
                why += "; класс " + hook.targetClass() + " не загружается: " + e;
            }
            if (!(bytecode && merged)) {
                problem = true;
                ExampleMod.LOGGER.error("Root Impact: хук запрета бендинга призраков '{}' НЕ подтверждён ({}).", hook.name(), why);
            }
        }
        if (access() == null) {
            problem = true;
        }
        try {
            Class.forName(FABRIC_CONTEXT, false, loader).getMethod("player");
        } catch (ReflectiveOperationException | LinkageError e) {
            problem = true;
            ExampleMod.LOGGER.error("Root Impact: не найден Context.player() для приказов бизону: {}", e.toString());
        }
        for (String dependency : AvatarGhostDependencies.verify(loader)) {
            problem = true;
            ExampleMod.LOGGER.error("Root Impact: зависимость очистки призрака НЕ подтверждена: {}", dependency);
        }
        if (!AvatarGhostCleanup.effectRegistryPresent()) {
            problem = true;
            ExampleMod.LOGGER.error("Root Impact: эффект avatarmod:air_bound не найден в реестре эффектов.");
        }
        incompatible = problem;
        if (!problem) {
            ExampleMod.LOGGER.info("Root Impact: запрет бендинга призраков активен; подтверждены {} хуков и все зависимости очистки "
                    + "(Avatar {}).", AvatarGhostVerification.HOOKS.length, version);
            return;
        }
        haltIfRequired(server, version, true);
    }

    /** Останавливает сервер, если несовместимость есть, а Limited Lives включён. Без обходов. */
    private static void haltIfRequired(MinecraftServer server, String version, boolean announce) {
        boolean lives;
        try {
            lives = LivesService.enabled();
        } catch (RuntimeException e) {
            lives = true;
        }
        if (!lives) {
            if (announce) {
                ExampleMod.LOGGER.warn("Root Impact: запрет бендинга призраков не подтверждён (см. ошибки выше), но Limited Lives выключен — "
                    + "призраков нет. При включении Lives сервер будет остановлен.");
            }
            return;
        }
        if (haltRequested) {
            return;
        }
        haltRequested = true;
        ExampleMod.LOGGER.error("Root Impact: СЕРВЕР ОСТАНАВЛИВАЕТСЯ: Limited Lives включён, Avatar {} установлен, но запрет бендинга "
                + "призраков/очистку подтвердить нельзя (ошибки выше). Обновите Root Impact под эту версию Avatar, удалите Avatar или "
                + "выключите Limited Lives.", version);
        server.halt(false);
    }

    /** Структурная несовместимость, обнаруженная во время работы (например, у Avatar поменялась структура): остановка. */
    static void reportIncompatible(String what, Throwable error) {
        incompatible = true;
        ExampleMod.LOGGER.error("Root Impact: несовместимость Avatar при очистке призраков ({}): {}", what, error.toString());
    }

    /** Вызывается при переходе в призрака; сама очистка выполнится в ближайшем серверном тике (см. Events). */
    public static void onGhostEnter(ServerPlayer player) {
        if (avatarLoaded() && player != null) {
            Events.PENDING.add(player.getUUID());
        }
    }

    // ---------------------------------------------------------------- атрибуция урона

    private static ServerPlayer playerOf(Entity e, boolean viaOwner) {
        if (e instanceof ServerPlayer sp) {
            return sp;
        }
        if (viaOwner) {
            if (e instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer sp) {
                return sp;
            }
            if (e instanceof OwnableEntity ownable && ownable.getOwner() instanceof ServerPlayer sp) {
                return sp;
            }
        }
        return null;
    }

    private static boolean isAvatarEntity(Entity e) {
        return e != null && AvatarCompat.MOD_ID.equals(
                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace());
    }

    private static boolean isAvatarDamage(DamageSource source) {
        return source.typeHolder().unwrapKey()
                .map(key -> AvatarCompat.MOD_ID.equals(key.location().getNamespace())).orElse(false);
    }

    // ---------------------------------------------------------------- события

    /** Серверные события запрета (регистрируются в ExampleMod). */
    public static class Events {
        /** Игроки, чью полную очистку нужно выполнить в ближайшем тике. */
        static final Set<java.util.UUID> PENDING = java.util.concurrent.ConcurrentHashMap.newKeySet();
        private int tick;

        @SubscribeEvent
        public void onServerTick(ServerTickEvent.Post event) {
            if (!avatarLoaded()) {
                return;
            }
            tick++;
            SCOPE.clear();
            commandActor = null;
            MinecraftServer server = event.getServer();
            if (incompatible && !haltRequested && tick % 200 == 0) {
                haltIfRequired(server, AvatarCompat.avatarVersion(), false);
            }
            boolean full = tick % 40 == 0;
            boolean light = tick % 10 == 0;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                State current = state(player);
                if (current == State.ALLOWED) {
                    PENDING.remove(player.getUUID());
                    continue;
                }
                if (current == State.UNKNOWN) {
                    terminateActions(player, false);
                    continue;
                }
                if (PENDING.remove(player.getUUID()) || full) {
                    AvatarGhostCleanup.full(server, player);
                    continue;
                }
                terminateActions(player, false);
                if (light) {
                    AvatarGhostCleanup.sweepModifiers(player);
                }
            }
        }

        /**
         * Урон ghost-атрибутирован: игрок-призрак как причина/прямой источник (обычные атаки призрака и так запрещены Limited
         * Lives) либо проектиль/приручённая сущность призрака ТОЛЬКО если это урон Avatar (тип avatarmod:* или сущность
         * avatarmod) — прочий урон от чужих владельцев не затрагивается.
         */
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public void onOutgoingDamage(LivingIncomingDamageEvent event) {
            if (event.isCanceled() || !avatarLoaded()) {
                return;
            }
            DamageSource source = event.getSource();
            Entity causing = source.getEntity();
            Entity direct = source.getDirectEntity();
            ServerPlayer direct1 = playerOf(causing, false);
            ServerPlayer direct2 = playerOf(direct, false);
            if ((direct1 != null && isGhost(direct1)) || (direct2 != null && isGhost(direct2))) {
                event.setCanceled(true);
                return;
            }
            boolean avatarOrigin = isAvatarDamage(source) || isAvatarEntity(direct) || isAvatarEntity(causing);
            if (!avatarOrigin) {
                return;
            }
            ServerPlayer o1 = playerOf(causing, true);
            ServerPlayer o2 = playerOf(direct, true);
            if ((o1 != null && blocks(o1)) || (o2 != null && blocks(o2))) {
                event.setCanceled(true);
            }
        }

        /**
         * Команды /bending: от призрака блокируются исполняющие способности ({@code avatar state}, {@code spirit}, {@code bison},
         * {@code storm}); консоль и живые игроки не затрагиваются. Для живого игрока источник запоминается на текущий тик —
         * это единственная атрибуция владельца отложенной молнии (см. GhostStormStrikesMixin).
         */
        @SubscribeEvent
        public void onCommand(CommandEvent event) {
            if (!avatarLoaded()) {
                return;
            }
            var source = event.getParseResults().getContext().getSource();
            String[] t = event.getParseResults().getReader().getString().trim().replaceFirst("^/", "")
                    .toLowerCase(Locale.ROOT).split("\\s+");
            int at = -1;
            for (int i = 0; i < t.length; i++) {
                String name = t[i].contains(":") ? t[i].substring(t[i].indexOf(':') + 1) : t[i];
                if (name.equals("bending")) {
                    at = i;
                    break;
                }
            }
            if (at < 0) {
                return;
            }
            if (!(source.getEntity() instanceof ServerPlayer player)) {
                commandActor = null;
                return;
            }
            if (blocks(player)) {
                boolean denied = at + 1 < t.length && (DENIED_ROOT.contains(t[at + 1]) || Arrays.asList(t).contains("storm")
                        || (t[at + 1].equals("avatar") && at + 2 < t.length && t[at + 2].equals("state")));
                if (denied) {
                    event.setCanceled(true);
                    source.sendFailure(Component.literal("Призрак не может использовать способности Avatar."));
                }
                commandActor = null;
            } else {
                commandActor = player.getUUID();
            }
        }

        /** Атрибуция статус-эффектов avatarmod: источник события либо игрок из области действия Avatar. */
        @SubscribeEvent
        public void onEffectAdded(MobEffectEvent.Added event) {
            if (!avatarLoaded()) {
                return;
            }
            UUID owner = event.getEffectSource() instanceof ServerPlayer sp ? sp.getUUID() : actor();
            AvatarGhostCleanup.recordEffect(event.getEntity(), event.getEffectInstance().getEffect(), owner);
        }

        @SubscribeEvent
        public void onEffectExpired(MobEffectEvent.Expired event) {
            if (avatarLoaded() && event.getEffectInstance() != null) {
                AvatarGhostCleanup.forgetEffect(event.getEntity(), event.getEffectInstance().getEffect());
            }
        }

        private static boolean avatarItem(net.minecraft.world.item.ItemStack stack) {
            return stack != null && !stack.isEmpty()
                    && AvatarCompat.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
        }

        /**
         * Предметы Avatar: {@code Item.useOn} (кувшины воды/земли) вызывается через RightClickBlock, который GhostHandler не
         * отменяет — запрещаем только использование ПРЕДМЕТА (блок открывается как обычно). Также дублируем отмену
         * использования предметов Avatar по воздуху (fail-closed при неизвестном состоянии).
         */
        @SubscribeEvent
        public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
            if (avatarLoaded() && event.getEntity() instanceof ServerPlayer p && avatarItem(event.getItemStack()) && blocks(p)) {
                event.setUseItem(TriState.FALSE);
            }
        }

        @SubscribeEvent
        public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
            if (avatarLoaded() && event.getEntity() instanceof ServerPlayer p && avatarItem(event.getItemStack()) && blocks(p)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
            }
        }
    }
}
