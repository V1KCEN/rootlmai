package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Необязательная совместимость с Avatar: Bending Arts (мод {@code avatarmod}, загружается через Connector).
 * <p>
 * Этот класс и всё его окружение НЕ импортируют {@code com.avatarmod.*}: обращение к моду идёт через {@link AvatarBridge}
 * (рефлексия), а миксины совместимости используют строковые {@code @Pseudo}-цели и применяются только если классы Avatar есть.
 * Если мода нет — ничего не происходит. Если мод есть, но версия или структура классов не поддерживаются, отключается
 * только эта совместимость (с понятным предупреждением), ROOT IMPACT продолжает работать.
 * Версия берётся из метаданных загруженного мода (у предоставленного JAR это 0.1.0, а не 0.3.0 из имени файла).
 */
public final class AvatarCompat {

    public static final String MOD_ID = "avatarmod";
    private static final String SUPPORTED_VERSION_PREFIX = "0.1.";

    private static volatile AvatarBridge bridge;
    private static int failures;

    private AvatarCompat() {
    }

    /** Версия загруженного Avatar из метаданных мода (единый источник для совместимости и запрета бендинга призраков). */
    public static String avatarVersion() {
        ModList list = ModList.get();
        if (list == null) {
            return "?";
        }
        return list.getModContainerById(MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString()).orElse("?");
    }

    /** true, если версия Avatar входит в поддерживаемую (0.1.x). */
    public static boolean versionSupported(String version) {
        return version.startsWith(SUPPORTED_VERSION_PREFIX) || version.equals("0.1");
    }

    /** Client resources are added only for the exact Avatar compatibility line supported by this addon. */
    public static boolean isPresentAndSupported() {
        return ModList.get().getModContainerById(MOD_ID)
                .map(container -> versionSupported(container.getModInfo().getVersion().toString()))
                .orElse(false);
    }

    public static boolean enabled() {
        return bridge != null;
    }

    static AvatarBridge bridge() {
        return bridge;
    }

    /** Вызывается один раз при инициализации мода (после загрузки списка модов). */
    public static void init() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            ExampleMod.LOGGER.info("Root Impact: Avatar: Bending Arts не установлен — совместимость отключена (это нормально).");
            return;
        }
        String version = avatarVersion();
        if (!versionSupported(version)) {
            ExampleMod.LOGGER.warn("Root Impact: версия Avatar: Bending Arts {} не поддерживается (ожидается 0.1.x) — "
                    + "совместимость с Avatar отключена, остальное работает.", version);
            return;
        }
        try {
            bridge = AvatarBridge.create();
            ExampleMod.LOGGER.info("Root Impact: совместимость с Avatar: Bending Arts {} включена.", version);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            bridge = null;
            ExampleMod.LOGGER.warn("Root Impact: структура классов Avatar: Bending Arts {} не совпала с ожидаемой — "
                    + "совместимость отключена, остальное работает.", version, e);
        }
        if (bridge != null) {
            // Проверка, что хук синхронизации пассажиров Carry Aloft применён (не бросает исключений).
            AvatarCarryAloftSync.audit();
            // Bloodbending: подтверждение, что у Bending Severing остался только Tier I за 14 Insight; проверка Yakone's Curse (7 Insight).
            AvatarSeveringTier.audit();
            // Raava: deterministic selection instead of the random roll.
            RaavaSelectionHooks.register();
            KohDialogueHooks.register();
            BisonCallsMixinPlugin.verify();
        }
    }

    /** Единый обработчик непредвиденных ошибок интеграции: логируем (ограниченно) и не роняем сервер. */
    static void fail(String what, Throwable error) {
        if (failures++ < 5) {
            ExampleMod.LOGGER.warn("Root Impact: ошибка совместимости с Avatar ({}): {}", what, error.toString());
        }
    }

    /** Переход игрока в призрака Limited Lives — единственный момент передачи Аватара (и Raava, и Vaatu). */
    public static void onGhostTransition(ServerPlayer player) {
        if (enabled()) {
            AvatarAccessManager.transferOnGhostTransition(player);
        }
    }

    /** Серверные события совместимости (загрузка истории, команды). */
    public static class Events {
        @SubscribeEvent
        public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
            if (enabled() && event.getEntity() instanceof ServerPlayer player) {
                AvatarLoadoutStore.recoverInterrupted(player, false);
            }
        }

        @SubscribeEvent
        public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
            if (enabled() && event.getEntity() instanceof ServerPlayer player) {
                AvatarLoadoutStore.recoverInterrupted(player, true);
            }
        }

        @SubscribeEvent
        public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
            if (enabled() && event.getEntity() instanceof ServerPlayer player) {
                AvatarLoadoutStore.recoverInterrupted(player, false);
            }
        }

        @SubscribeEvent
        public void onServerStarted(ServerStartedEvent event) {
            AvatarHistory.attach(event.getServer().overworld());
            AvatarGhostGate.audit(event.getServer());
            if (enabled()) {
                // Force optional targets to load so required injection points are checked before gameplay.
                try {
                    ClassLoader loader = AvatarCompat.class.getClassLoader();
                    Class.forName("com.avatarmod.bending.earth.Tunneling$Action", false, loader);
                    Class.forName("com.avatarmod.bending.BendingManager", false, loader);
                    Class.forName("com.avatarmod.bending.blood.BendingSevering$Action", false, loader);
                } catch (ClassNotFoundException | LinkageError e) {
                    AvatarCompat.fail("Avatar gameplay mixin targets", e);
                }
                AvatarSeveringTier.verifyRuntime();
                AvatarGameplayMixinPlugin.audit();
                BloodSeveringDurationManager.audit();
            }
        }

        @SubscribeEvent
        public void onRegisterCommands(RegisterCommandsEvent event) {
            AvatarCommands.register(event.getDispatcher());
        }
    }
}
