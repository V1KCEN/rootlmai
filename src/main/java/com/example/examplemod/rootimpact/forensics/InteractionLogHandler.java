package com.example.examplemod.rootimpact.forensics;

import com.example.examplemod.rootimpact.content.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Событийная регистрация действий с блоками для {@link InteractionLog}. Каждый блок мира НЕ отслеживается постоянно:
 * запись создаётся только в момент реального действия игрока.
 * <ul>
 *   <li>Контейнеры (с блок-сущностью): при открытии делается лёгкий снимок содержимого (предмет -> количество), при
 *       закрытии вычисляется разница — так корректно учитываются клики, Shift-клики, перетаскивание и любые другие способы.
 *       Записываются «положил»/«забрал» с количеством либо «открыл, содержимое не изменялось».</li>
 *   <li>Двери, люки, калитки, кнопки, рычаги и другие интерактивные блоки — «использовал».</li>
 *   <li>Установка и разрушение блоков игроками.</li>
 * </ul>
 * Известное ограничение: если содержимое контейнера меняется автоматикой (воронка) во время открытия, изменение
 * относится к закрывшему игроку. Эндер-сундуки (личные) не записываются.
 */
public class InteractionLogHandler {

    private static final int PENDING_TICKS = 5;

    private record Pending(InteractionLog.Key key, int tick) {
    }

    private static final class Session {
        final AbstractContainerMenu menu;
        final InteractionLog.Key key;
        final Map<Item, Integer> before;
        final InteractionLog.Entry openEntry;
        final String name;
        final UUID playerId;

        Session(AbstractContainerMenu menu, InteractionLog.Key key, Map<Item, Integer> before,
                InteractionLog.Entry openEntry, String name, UUID playerId) {
            this.menu = menu;
            this.key = key;
            this.before = before;
            this.openEntry = openEntry;
            this.name = name;
            this.playerId = playerId;
        }
    }

    private final Map<UUID, Pending> pending = new HashMap<>();
    private final Map<UUID, Session> sessions = new HashMap<>();

    // ------------------------------------------------------------------
    // Ключ блока
    // ------------------------------------------------------------------

    /** Ключ журнала: для двойного сундука обе половины имеют один ключ. */
    public static InteractionLog.Key keyFor(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        long posKey = pos.asLong();
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            posKey = Math.min(posKey, pos.relative(ChestBlock.getConnectedDirection(state)).asLong());
        }
        return new InteractionLog.Key(level.dimension(), posKey);
    }

    private static boolean isContainerBlock(Level level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.ENDER_CHEST)) return false;
        BlockEntity entity = level.getBlockEntity(pos);
        return entity != null && state.getMenuProvider(level, pos) != null;
    }

    private static boolean isInteractive(BlockState state) {
        Block block = state.getBlock();
        return block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock
                || block instanceof ButtonBlock || block instanceof LeverBlock || block instanceof BellBlock
                || block instanceof NoteBlock || block instanceof DiodeBlock || block instanceof JukeboxBlock
                || block instanceof LecternBlock || block instanceof DaylightDetectorBlock;
    }

    // ------------------------------------------------------------------
    // Взаимодействие с блоком
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (event.getItemStack().is(ModContent.FINGERPRINT_POWDER.get())) return; // исследование не журналируется
        // Как в ванили: с предметом в руке и приседанием блок не активируется
        if (player.isSecondaryUseActive() && (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty())) return;

        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);

        if (isContainerBlock(level, pos, state)) {
            this.pending.put(player.getUUID(), new Pending(keyFor(level, pos), player.tickCount));
        } else if (isInteractive(state)) {
            InteractionLog.INSTANCE.add(keyFor(level, pos), player.getUUID(), player.getGameProfile().getName(),
                    InteractionLog.Type.USE, "", 0);
        }
    }

    // ------------------------------------------------------------------
    // Контейнеры
    // ------------------------------------------------------------------

    private static Map<Item, Integer> snapshot(AbstractContainerMenu menu, Player player) {
        Map<Item, Integer> contents = new HashMap<>();
        for (Slot slot : menu.slots) {
            Container container = slot.container;
            if (container == player.getInventory() || container instanceof ResultContainer
                    || container instanceof CraftingContainer) continue;
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty()) contents.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return contents;
    }

    @SubscribeEvent
    public void onContainerOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Pending bound = this.pending.remove(player.getUUID());
        if (bound == null || player.tickCount - bound.tick() > PENDING_TICKS) return;

        String name = player.getGameProfile().getName();
        InteractionLog.Entry open = InteractionLog.INSTANCE.add(bound.key(), player.getUUID(), name,
                InteractionLog.Type.OPEN, "", 0);
        this.sessions.put(player.getUUID(), new Session(event.getContainer(), bound.key(),
                snapshot(event.getContainer(), player), open, name, player.getUUID()));
    }

    @SubscribeEvent
    public void onContainerClose(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Session session = this.sessions.get(player.getUUID());
        if (session == null || session.menu != event.getContainer()) return;
        this.sessions.remove(player.getUUID());

        Map<Item, Integer> after = snapshot(event.getContainer(), player);
        boolean changed = false;
        for (Map.Entry<Item, Integer> entry : session.before.entrySet()) {
            int delta = after.getOrDefault(entry.getKey(), 0) - entry.getValue();
            changed |= logDelta(session, entry.getKey(), delta);
        }
        for (Map.Entry<Item, Integer> entry : after.entrySet()) {
            if (!session.before.containsKey(entry.getKey())) {
                changed |= logDelta(session, entry.getKey(), entry.getValue());
            }
        }
        if (!changed) {
            session.openEntry.type = InteractionLog.Type.OPEN_UNCHANGED;
        }
    }

    private static boolean logDelta(Session session, Item item, int delta) {
        if (delta == 0) return false;
        InteractionLog.INSTANCE.add(session.key, session.playerId, session.name,
                delta > 0 ? InteractionLog.Type.PUT : InteractionLog.Type.TAKE,
                BuiltInRegistries.ITEM.getKey(item).toString(), Math.abs(delta));
        return true;
    }

    // ------------------------------------------------------------------
    // Установка и разрушение блоков
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof Level level)) return;
        InteractionLog.INSTANCE.add(keyFor(level, event.getPos()), player.getUUID(), player.getGameProfile().getName(),
                InteractionLog.Type.PLACE, BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()).toString(), 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof Level level)) return;
        InteractionLog.INSTANCE.add(keyFor(level, event.getPos()), player.getUUID(), player.getGameProfile().getName(),
                InteractionLog.Type.BREAK, BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).toString(), 1);
    }

    // ------------------------------------------------------------------
    // Служебное
    // ------------------------------------------------------------------

    /** Раз в секунду: снятие устаревших событий (O(1) на событие) и забытых привязок. */
    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 == 0) {
            InteractionLog.INSTANCE.expire(System.currentTimeMillis());
            if (this.pending.size() > 64) this.pending.clear();
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        this.pending.remove(id);
        this.sessions.remove(id);
        PlayerTrails.forget(id);
        com.example.examplemod.rootimpact.vanish.VanishState.get().forgetReveal(id);
    }
}
