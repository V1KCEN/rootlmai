package com.example.examplemod.rootimpact.creative;

import com.example.examplemod.ExampleMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Обработчик системы Creative Limit (сервер, NeoForge EVENT_BUS).
 * <p>
 * Отвечает за:
 * <ul>
 *   <li>загрузку/сохранение состояния из сохранения мира;</li>
 *   <li>per-tick поддержку меток ограничения (здоровье, уязвимость, свечение);</li>
 *   <li>сброс счётчика выдач при выходе из Creative;</li>
 *   <li>запрет установки блоков из реестра {@code registerblock};</li>
 *   <li>декоративную метку «Взять извне»: ей помечаются предметы, вынесенные из инвентаря игрока наружу
 *       ограниченного игрока (подбор с земли, крафт, переплавка, выброс, передача в контейнер).
 *       Метка НЕ даёт прав, НЕ снимает ограничения и НЕ используется как обход (не ставится автоматически: не для всего инвентаря, не каждый тик)
 *       {@code registeritem}/{@code registerblock} — только отображается в tooltip;</li>
 *   <li>регистрацию команд {@code /creativelimit} (включая подкоманды
 *       {@code registeritem}/{@code registerblock}).</li>
 * </ul>
 * Проверки пакетов Creative Menu живут в миксине
 * {@code CreativeLimitCreativeSlotMixin} и вызывают
 * {@link CreativeLimitEnforcement}.
 */
public class CreativeLimitHandler {

    /** Игроки, которым уже применены метки ограничения (нужно для корректного снятия) */
    private static final Set<UUID> MARKED = ConcurrentHashMap.newKeySet();

    // ------------------------------------------------------------------
    // Жизненный цикл сервера
    // ------------------------------------------------------------------

    /** Загружает сохранённое состояние Creative Limit из мира. */
    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        CreativeLimitState.attach(event.getServer().overworld());
        CreativeLimitState state = CreativeLimitState.get();
        ExampleMod.LOGGER.info(
                "Root Impact: Creative Limit — состояние загружено (ограничить всех: {}, игроков точечно: {}, предметов в registeritem: {}, блоков в registerblock: {}).",
                state.isLimitAll(), state.getLimitedPlayers().size(),
                state.getRegisteredItems().size(), state.getRegisteredBlocks().size());
    }

    /** Дополнительное сохранение при остановке сервера. */
    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        event.getServer().overworld().getDataStorage().save();
        ExampleMod.LOGGER.info("Root Impact: Creative Limit — состояние сохранено.");
    }

    // ------------------------------------------------------------------
    // Игроки
    // ------------------------------------------------------------------

    /** При входе игрока сразу применяем ограничение, если оно на нём. */
    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!CreativeLimitState.get().isLimited(player)) return;
        if (!player.isCreative()) return;                 // метки живут только в Creative
        MARKED.add(player.getUUID());
        CreativeLimitPlayerState.apply(player);
    }

    /** При выходе снимаем признак применения (состояние в мире сохраняется). */
    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MARKED.remove(player.getUUID());
        CreativeLimitEnforcement.clearLedger(player.getUUID());
    }

    /**
     * Каждый тик поддерживаем здоровье/уязвимость/свечение ограниченного игрока.
     * <p>
     * ВАЖНО: метод обязан быть помечен {@code @SubscribeEvent}. Раньше аннотации не было, поэтому тик
     * не вызывался вообще: бонус здоровья и свечение после выхода из Creative не снимались
     * (постоянный +HP), а ожидающие выбросы из Creative Menu не истекали.
     */
    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        if (CreativeLimitState.get().isLimited(player) && player.isCreative()) {
            MARKED.add(player.getUUID());
            CreativeLimitPlayerState.apply(player);
        } else if (MARKED.remove(player.getUUID())) {
            CreativeLimitPlayerState.clear(player);
        } else {
            // Страховка: модификатор здоровья Creative Limit не должен жить вне ограниченного Creative
            CreativeLimitPlayerState.clearHealth(player);
        }

        // Раз в секунду снимаем устаревшую метку taken_outside (она ломала стакаемость)
        if (player.tickCount % 20 == 0) {
            stripLegacyMarker(player);
        }

        // Выброс из Creative Menu, не подтверждённый уменьшением слота в тот же тик (то есть Q по
        // предмету creative-меню), окончательно отклоняется: в мир ничего не падает.
        CreativeLimitEnforcement.expirePendingDrops(player);
        CreativeLimitEnforcement.expireRemovals(player);
    }

    /** Смена режима игры: выход из Creative сбрасывает израсходованный лимит выборок. */
    @SubscribeEvent
    public void onGameModeChange(PlayerEvent.PlayerChangeGameModeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!CreativeLimitState.get().isLimited(player)) return;

        if (event.getNewGameMode() == GameType.CREATIVE) {
            MARKED.add(player.getUUID());
            CreativeLimitPlayerState.apply(player);
        } else {
            // Выход из Creative — лимит выборок начинается заново
            CreativeLimitState.get().resetGrants(player.getUUID());
            CreativeLimitPlayerState.restoreVanillaAbilities(player);
        }
    }

    /** Запрет установки блоков из реестра {@code registerblock}. */
    @SubscribeEvent
    public void onEntityPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CreativeLimitEnforcement.handleBlockPlace(player, event);
    }

    // ------------------------------------------------------------------
    // Метка «Взято извне» (предметы из творческого инвентаря)
    // ------------------------------------------------------------------

    /**
     * Метка ставится в {@link CreativeLimitEnforcement#handleCreativeSlot} в момент, когда предмет
     * реально выдаётся из Creative Menu (а не просто перемещается внутри инвентаря). Значение компонента
     * всегда одинаково, поэтому метка не мешает стакаемости (см. {@link CreativeLimitData#CREATIVE_ORIGIN}).
     * <p>
     * Прежняя логика («Взять извне» на подобранных/скрафченных/выброшенных предметах ограниченного игрока)
     * удалена: она помечала часть одинаковых предметов и не позволяла им объединяться. Устаревший компонент
     * {@code taken_outside} снимается с предметов в инвентаре, чтобы они снова складывались.
     */
    private static void stripLegacyMarker(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        boolean changed = false;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.has(CreativeLimitData.TAKEN_OUTSIDE.get())) {
                stack.remove(CreativeLimitData.TAKEN_OUTSIDE.get());
                changed = true;
            }
        }
        if (changed) {
            player.inventoryMenu.broadcastChanges();
        }
    }

    /** Тултип «Взято извне»: один раз, стилизованный, не затрагивает название и остальные строки. */
    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        if (!CreativeLimitData.isCreativeOrigin(event.getItemStack())) return;

        List<Component> tooltip = event.getToolTip();
        for (Component line : tooltip) {
            if (line.getString().contains(CreativeLimitData.CREATIVE_ORIGIN_LABEL)) return; // не дублируем
        }
        tooltip.add(Component.literal("\u25C6 ").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(CreativeLimitData.CREATIVE_ORIGIN_LABEL)
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC)));
    }

    // ------------------------------------------------------------------
    // Команды
    // ------------------------------------------------------------------

    /** Регистрирует команды системы. */
    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CreativeLimitCommands.register(event.getDispatcher());
    }

    // ------------------------------------------------------------------
    // Вспомогательное (используется командами)
    // ------------------------------------------------------------------

    /** Помечает игрока как «метки применены» (чтобы снятие состояния было корректным). */
    public static void markApplied(Player player) {
        MARKED.add(player.getUUID());
    }

    /** Снимает признак применения меток. */
    public static void unmarkApplied(Player player) {
        MARKED.remove(player.getUUID());
    }
}
