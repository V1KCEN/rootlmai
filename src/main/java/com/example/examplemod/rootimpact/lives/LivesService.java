package com.example.examplemod.rootimpact.lives;

import com.example.examplemod.ExampleMod;
import com.example.examplemod.RootImpactConfig;
import com.example.examplemod.rootimpact.tagri.TagRiHandler;
import com.example.examplemod.rootimpact.vanish.VanishTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Логика Limited Lives: списание жизней, переход в призрака с изъятием вещей и возврат вещей.
 * <p>
 * Жизни — оставшийся запас, а не счётчик смертей: при максимуме 10 игрок идёт 10/10 -> 9/10 -> ... -> 1/10, а смерть
 * при 1/10 делает его призраком (у призрака показывается 0). У живого игрока 0 жизней быть не может.
 * Призрак — обычный игрок в Survival (не Spectator): невидим (через общий механизм Vanish, но НЕ через записи
 * Vanish — поэтому административный Vanish не затрагивается), мобы его игнорируют, вещей у него нет.
 */
public final class LivesService {

    private LivesService() {
    }

    public static boolean enabled() {
        return LivesState.config(RootImpactConfig.LIVES_ENABLED::get);
    }

    // ------------------------------------------------------------------
    // Смерть
    // ------------------------------------------------------------------

    /** Вызывается при смерти игрока (после обработки Deathdrop). */
    public static void onPlayerDeath(ServerPlayer player) {
        if (!enabled()) return;

        LivesState state = LivesState.get();
        UUID id = player.getUUID();
        if (LivesState.isGhost(id)) return; // смерть призрака ничего не меняет

        // Жизни — оставшийся запас: 10/10 -> 9/10 -> ... -> 1/10. У живого игрока никогда не бывает 0.
        // Смерть при 1 жизни переводит игрока в призрака (максимум жизней при этом не меняется).
        int lives = state.getLives(id);
        if (lives > 1) {
            state.setLives(id, lives - 1);
            return;
        }
        startGhost(player);
    }

    private static void startGhost(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        LivesState state = LivesState.get();

        // «Погребальный залог» срабатывает только при фактическом переходе в призрака,
        // независимо от настройки временного изъятия остального инвентаря.
        TagRiHandler.dropGhostdropItems(player);

        List<LivesState.StashedItem> stash = new ArrayList<>();
        if (RootImpactConfig.LIVES_GHOST_STASH_INVENTORY.get()) {
            // 1) Deathdrop: выпадает один раз по существующим правилам и удаляется из инвентаря —
            //    в хранилище он не попадёт (повторный вызов безопасен: предметов уже нет).
            TagRiHandler.dropDeathdropItems(player);

            // 2) Всё остальное временно изымается
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.isEmpty()) continue;
                stash.add(new LivesState.StashedItem(slot, stack.copy()));
                inventory.setItem(slot, ItemStack.EMPTY);
            }
            player.inventoryMenu.broadcastChanges();
        }

        long until = System.currentTimeMillis() + RootImpactConfig.LIVES_GHOST_SECONDS.get() * 1000L;
        state.startGhost(player.getUUID(), until, stash);

        // Сразу сбрасываем данные мира на диск (см. защиту от дублирования в restore/onLogin)
        flush(server);
        VanishTracker.updateForAll(player);
        refreshGhostVisibility(server);

        // Запрет бендинга Avatar для призрака: сразу завершаем его активные действия (дальше защищают хуки активации и блок урона)
        com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate.onGhostEnter(player);

        // Передача Аватара (Raava/Vaatu) — ровно здесь, при настоящем переходе в призрака (обычные смерти не передают)
        com.example.examplemod.rootimpact.compat.avatar.AvatarCompat.onGhostTransition(player);

        // Эффекты перехода: звук призыва визера и фиолетовые частицы (один раз, сервером, без дублей на клиенте)
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0, player.getZ(),
                40, 0.5, 0.8, 0.5, 0.05);
        level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(),
                30, 0.5, 0.8, 0.5, 0.3);
        ExampleMod.LOGGER.info("Root Impact: {} стал призраком (изъято слотов: {}).", player.getGameProfile().getName(), stash.size());
    }

    // ------------------------------------------------------------------
    // Возврат
    // ------------------------------------------------------------------

    /**
     * Выводит онлайн-игрока из состояния призрака: возвращает вещи (ровно один раз), снимает ограничения Limited Lives
     * и выставляет жизни после призрака. Вещи сначала выдаются, и только потом запись о них удаляется.
     */
    public static void restore(ServerPlayer player) {
        LivesState state = LivesState.get();
        UUID id = player.getUUID();
        if (!LivesState.isGhost(id)) return;

        List<LivesState.StashedItem> stash = state.getStash(id);
        Inventory inventory = player.getInventory();
        for (LivesState.StashedItem item : stash) {
            ItemStack stack = item.stack().copy();
            int slot = item.slot();
            if (slot >= 0 && slot < inventory.getContainerSize() && inventory.getItem(slot).isEmpty()) {
                inventory.setItem(slot, stack);
            } else {
                // Слот занят вопреки ограничениям: предмет не уничтожается — в свободный слот или к ногам игрока
                inventory.placeItemBackInInventory(stack);
            }
        }
        player.inventoryMenu.broadcastChanges();

        state.endGhost(id);
        // Полное количество жизней: берётся актуальный максимум ИГРОКА (личный максимум, выданный командой,
        // сохраняется: 10/10 при глобальном максимуме 7). Жёсткого значения здесь нет.
        int configured = RootImpactConfig.LIVES_AFTER_GHOST.get();
        int max = state.maxLives(id);
        state.setLives(id, configured > 0 ? Math.min(configured, max) : max);

        // Обычные способности Survival, полное здоровье и сытость, возрождение на личной точке
        GhostAbilities.clear(player);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(5.0F);
        sendToPersonalSpawn(player);

        flush(player.getServer());
        VanishTracker.updateForAll(player);
        refreshGhostVisibility(player.getServer());
        player.displayClientMessage(Component.literal("Вы вернулись в мир. Вещи возвращены."), true);
    }

    /** Переносит игрока на его личную точку возрождения (кровать/якорь) или на мировую, если её нет. */
    private static void sendToPersonalSpawn(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;

        ServerLevel level = server.getLevel(player.getRespawnDimension());
        BlockPos spawn = player.getRespawnPosition();
        if (level == null) {
            level = server.overworld();
            spawn = null;
        }
        if (spawn == null) spawn = level.getSharedSpawnPos();

        // Ищем свободное место стоя: кровать/якорь имеют коллизию — поднимаемся выше
        BlockPos.MutableBlockPos pos = spawn.mutable();
        for (int i = 0; i < 16; i++) {
            BlockPos above = pos.above();
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
                break;
            }
            pos.move(0, 1, 0);
        }
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), player.getXRot());
    }

    /**
     * Призраки видят друг друга: при появлении/исчезновении призрака пересчитываем видимость всех призраков
     * (как целей), чтобы новый призрак начал видеть остальных.
     */
    public static void refreshGhostVisibility(MinecraftServer server) {
        if (server == null) return;
        for (UUID ghostId : LivesState.get().ghostIds()) {
            ServerPlayer ghost = server.getPlayerList().getPlayer(ghostId);
            if (ghost != null) VanishTracker.updateForAll(ghost);
        }
    }

    /** Защита от дублирования после сбоя: убирает из инвентаря призрака предметы, которые уже лежат в хранилище. */
    public static void dedupeAgainstStash(ServerPlayer player) {
        LivesState state = LivesState.get();
        Inventory inventory = player.getInventory();
        boolean changed = false;
        for (LivesState.StashedItem item : state.getStash(player.getUUID())) {
            int slot = item.slot();
            if (slot < 0 || slot >= inventory.getContainerSize()) continue;
            ItemStack current = inventory.getItem(slot);
            if (!current.isEmpty() && ItemStack.isSameItemSameComponents(current, item.stack())
                    && current.getCount() == item.stack().getCount()) {
                inventory.setItem(slot, ItemStack.EMPTY);
                changed = true;
            }
        }
        if (changed) player.inventoryMenu.broadcastChanges();
    }

    /** Принудительно сохраняет данные мира и игроков (редкие события: переход в призрака и возврат). */
    static void flush(MinecraftServer server) {
        if (server == null) return;
        server.overworld().getDataStorage().save();
        server.getPlayerList().saveAll();
    }

    public static String formatRemaining(long millis) {
        long seconds = Math.max(0L, millis / 1000L);
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
