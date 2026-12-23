package com.example.examplemod.rootimpact.compat.avatar;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.example.examplemod.ExampleMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Источники доступа к элементам. Активный доступ — объединение источников: рождение, команды, статус Аватара, Гнозис и т.д.
 * Avatar не различает источники, поэтому ROOT IMPACT отслеживает только ОДИН источник — Гнозис:
 * <ul>
 *   <li>Гнозис в обычном инвентаре игрока (хотбар, основные слоты, вторая рука; броня, сундуки, Эндер-сундук, земля и
 *       вложенные контейнеры не считаются) даёт доступ к элементу. Считается количество Гнозисов НА ЭЛЕМЕНТ.</li>
 *   <li>Если элемент уже был у игрока из другого источника, Гнозис его не «забирает»: доступ выдаётся и помечается
 *       «только Гнозис» ({@link AvatarHistory#markGnosisOnly}) лишь тогда, когда до этого доступа не было.</li>
 *   <li>Когда последний Гнозис элемента уходит из инвентаря, снимается ТОЛЬКО помеченный «только Гнозис» доступ;
 *       любой иной источник (рождение, команда, Аватар) сохраняется. Если другой источник выдаст элемент, пока Гнозис
 *       удерживает доступ, пометка снимается (см. {@link #onExternalGrant}) и доступ становится постоянным.</li>
 *   <li>Прогрессия не затрагивается: удаление доступа её не стирает (миксины AvatarCompat), а возврат элемента возвращает
 *       прежнюю прогрессию.</li>
 * </ul>
 * Синхронизация: безопасная периодическая сверка раз в секунду + немедленная сверка на следующем тике после событий
 * инвентаря (подбор, выброс, закрытие контейнера, вход, возрождение, смена измерения).
 */
public class AvatarAccessManager {

    private static final int RECONCILE_INTERVAL_TICKS = 20;

    /** Единственные элементы, для которых существует Гнозис. */
    static final Set<ResourceLocation> GNOSIS_ELEMENTS = Stream.of("air", "fire", "earth", "water", "energybending")
            .map(path -> ResourceLocation.fromNamespaceAndPath(AvatarCompat.MOD_ID, path))
            .collect(Collectors.toUnmodifiableSet());

    private final Set<UUID> dirty = new HashSet<>();
    /** Игроки, чьи элементы уже проверены в этой сессии на неинициализированную прогрессию. */
    private final Set<UUID> repaired = new HashSet<>();
    /** Для сопоставления BendingData -> игрок не нужно: данные берутся напрямую по игроку. */
    private final Map<UUID, Boolean> avatarState = new HashMap<>();

    // ------------------------------------------------------------------
    // События-триггеры
    // ------------------------------------------------------------------

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (!AvatarCompat.enabled()) return;
        MinecraftServer server = event.getServer();
        boolean periodic = server.getTickCount() % RECONCILE_INTERVAL_TICKS == 0;
        if (!periodic && this.dirty.isEmpty()) return;

        if (periodic) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                reconcile(player);
            }
            this.dirty.clear();
        } else {
            for (UUID id : new HashSet<>(this.dirty)) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null) reconcile(player);
            }
            this.dirty.clear();
        }
    }

    private void mark(net.minecraft.world.entity.player.Player player) {
        this.dirty.add(player.getUUID());
    }

    @SubscribeEvent
    public void onPickup(ItemEntityPickupEvent.Post event) {
        mark(event.getPlayer());
    }

    @SubscribeEvent
    public void onToss(ItemTossEvent event) {
        mark(event.getPlayer());
    }

    @SubscribeEvent
    public void onContainerClose(PlayerContainerEvent.Close event) {
        mark(event.getEntity());
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        mark(event.getEntity());
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        mark(event.getEntity());
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        mark(event.getEntity());
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        // Перед выходом сохраняем приобретённое и снимаем временный доступ из Гнозиса не нужно: он пересчитается при входе
        UUID id = event.getEntity().getUUID();
        this.dirty.remove(id);
        this.avatarState.remove(id);
        this.repaired.remove(id);
    }

    // ------------------------------------------------------------------
    // Сверка
    // ------------------------------------------------------------------

    /** Гнозисы в обычном инвентаре: слоты 0..35 (хотбар и основные) и вторая рука. Броня не учитывается. */
    private static Map<ResourceLocation, Integer> countGnosis(ServerPlayer player) {
        Map<ResourceLocation, Integer> counts = new HashMap<>();
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.items) {
            addGnosis(counts, stack);
        }
        for (ItemStack stack : inventory.offhand) {
            addGnosis(counts, stack);
        }
        return counts;
    }

    private static void addGnosis(Map<ResourceLocation, Integer> counts, ItemStack stack) {
        ResourceLocation id = GnosisContent.elementOf(stack);
        if (id != null) counts.merge(id, stack.getCount(), Integer::sum);
    }

    void reconcile(ServerPlayer player) {
        AvatarBridge bridge = AvatarCompat.bridge();
        if (bridge == null) return;
        try {
            UUID uuid = player.getUUID();
            AvatarHistory history = AvatarHistory.get();
            Object data = bridge.data(player);
            if (data == null) return;
            // Во время Avatar State ничего не меняем: по окончании Avatar восстанавливает прежние слоты,
            // и изменения, сделанные сейчас, рассинхронизировали бы их. Сверка повторится после выхода.
            if (bridge.avatarStateActive(player)) return;

            // 1) История: всё, что у игрока есть из самостоятельных источников (временный доступ Гнозиса не считается)
            Set<ResourceLocation> current = new HashSet<>(bridge.elementIds(data));
            for (ResourceLocation id : current) {
                if (!history.isGnosisOnly(uuid, id)) history.record(uuid, id);
            }

            // Однократно за сессию чиним элементы, выданные старым способом (без стартового Insight)
            if (this.repaired.add(uuid)) {
                for (ResourceLocation id : current) {
                    Object element = bridge.elementById(id);
                    if (element != null && bridge.dropUninitializedProgress(data, element)) {
                        grantAsGnosis(bridge, player, element);
                    }
                }
            }

            // 2) Игрок только что стал Аватаром: возвращаем все ранее приобретённые элементы (прогрессия берётся из прежних записей)
            boolean avatar = bridge.spirit(data) > 0;
            Boolean was = this.avatarState.put(uuid, avatar);
            if (avatar && was != null && !was) {
                restoreHistory(player);
                current = new HashSet<>(bridge.elementIds(data));
            }

            // 3) Гнозис: выдача
            boolean changed = false;
            Map<ResourceLocation, Integer> counts = countGnosis(player);
            for (ResourceLocation id : counts.keySet()) {
                if (!GNOSIS_ELEMENTS.contains(id)) continue;
                Object element = bridge.elementById(id);
                if (element == null) continue;                  // неизвестный/повреждённый id: ничего не выдаём
                boolean held = current.contains(id);
                // Доступ уже есть. Повторная инициализация нужна только Гнозис-элементу без прогрессии (после reset).
                if (held && !(history.isGnosisOnly(uuid, id) && !bridge.hasProgress(data, element))) continue;
                if (!held) history.markGnosisOnly(uuid, id);
                bridge.dropUninitializedProgress(data, element);
                grantAsGnosis(bridge, player, element);
                current.add(id);
                changed = true;
            }

            // 4) Гнозис: снятие только Гнозис-доступа, когда последний Гнозис элемента покинул инвентарь
            boolean revoked = false;
            // Стек «на курсоре» при перекладывании удерживает уже выданный доступ (но не выдаёт новый)
            ResourceLocation carried = GnosisContent.elementOf(player.containerMenu.getCarried());
            for (ResourceLocation id : history.gnosisOnly(uuid)) {
                if (counts.getOrDefault(id, 0) > 0 || id.equals(carried)) continue;
                if (current.contains(id)) {
                    Object element = bridge.elementById(id);
                    if (element != null) {
                        bridge.remove(data, element);          // доступ снят; прогрессия сохраняется миксинами
                        changed = true;
                        revoked = true;
                    }
                }
                history.unmarkGnosisOnly(uuid, id);
            }

            if (revoked) bridge.afterRevoke(player, data);
            if (changed) bridge.markDirty(player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("сверка доступа игрока " + player.getGameProfile().getName(), e);
        }
    }

    private static void grantAsGnosis(AvatarBridge bridge, ServerPlayer player, Object element) {
        AvatarGuards.runAsGnosisGrant(() -> {
            try {
                bridge.grant(player, element);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    // ------------------------------------------------------------------
    // Хуки из миксинов и событий жизненного цикла
    // ------------------------------------------------------------------

    /** Любая законная выдача элемента Avatar (команда, рождение, статус Аватара и т.д.): история и «постоянный» источник. */
    public static void onExternalGrant(ServerPlayer player, Object element) {
        if (!AvatarCompat.enabled() || AvatarGuards.gnosisGrantInProgress()) return;
        try {
            ResourceLocation id = AvatarCompat.bridge().idOf(element);
            AvatarHistory history = AvatarHistory.get();
            history.record(player.getUUID(), id);
            history.unmarkGnosisOnly(player.getUUID(), id); // у элемента появился самостоятельный источник
            // Выполняется в начале grantElement: пустая запись от старой выдачи не должна лишить стартового Insight
            AvatarBridge bridge = AvatarCompat.bridge();
            bridge.dropUninitializedProgress(bridge.data(player), element);
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("запись выдачи элемента", e);
        }
    }

    /** Игрок только что стал Аватаром (Raava или Vaatu): возвращаем историю приобретённых элементов. */
    public static void restoreHistory(ServerPlayer player) {
        AvatarBridge bridge = AvatarCompat.bridge();
        if (bridge == null) return;
        try {
            Object data = bridge.data(player);
            boolean changed = false;
            for (ResourceLocation id : AvatarHistory.get().acquired(player.getUUID())) { // только история ЭТОГО игрока
                Object element = bridge.elementById(id);
                if (element != null && !bridge.elementIds(data).contains(id)) {
                    if (AvatarHistory.get().isGnosisOnly(player.getUUID(), id)) continue;
                    bridge.dropUninitializedProgress(data, element);
                    grantAsGnosis(bridge, player, element); // существующий прогресс не перезаписывается
                    changed = true;
                }
            }
            if (changed) bridge.markDirty(player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("восстановление истории элементов", e);
        }
    }

    /**
     * Единственная точка передачи Аватара: настоящий переход игрока в призрака Limited Lives.
     * Вызывается из {@code LivesService.startGhost} ровно один раз за переход; повтор безопасен — после передачи
     * у игрока больше нет духа, и метод ничего не делает.
     */
    public static void transferOnGhostTransition(ServerPlayer player) {
        AvatarBridge bridge = AvatarCompat.bridge();
        if (bridge == null) return;
        try {
            Object data = bridge.data(player);
            int spirit = bridge.spirit(data);
            if (spirit <= 0) return; // не Аватар (ни Raava, ни Vaatu) либо уже передан

            AvatarHistory history = AvatarHistory.get();
            for (ResourceLocation id : bridge.elementIds(data)) { // фиксируем всё, кроме временного, до передачи
                if (!history.isGnosisOnly(player.getUUID(), id)) history.record(player.getUUID(), id);
            }
            if (bridge.passOn(player, spirit)) {
                ExampleMod.LOGGER.info("Root Impact: Аватар (дух {}) игрока {} передан при переходе в призрака.",
                        spirit, player.getGameProfile().getName());
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("передача Аватара при переходе в призрака", e);
        }
    }
}
