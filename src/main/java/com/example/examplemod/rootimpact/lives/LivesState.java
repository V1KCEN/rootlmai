package com.example.examplemod.rootimpact.lives;

import com.example.examplemod.ExampleMod;
import com.example.examplemod.RootImpactConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Постоянное (SavedData) хранилище Limited Lives: жизни игроков, состояние призрака (реальное время окончания в мс)
 * и временно изъятые вещи призраков (с полными компонентами предметов и исходными слотами).
 * <p>
 * Вещи хранятся не в {@code HashMap} «на лету», а в данных мира: они переживают выход игрока, перезапуск
 * сервера и смену измерения. Время окончания призрака — абсолютное ({@link System#currentTimeMillis()}),
 * поэтому время, прошедшее при выключенном сервере, тоже засчитывается.
 */
public class LivesState extends SavedData {

    public static final String DATA_NAME = ExampleMod.MODID + "_lives";

    private static LivesState instance = new LivesState();

    /** Быстрая потокобезопасная копия множества призраков (для проверок видимости из любых потоков). */
    private static final Set<UUID> GHOSTS = ConcurrentHashMap.newKeySet();

    /** Изъятый предмет: исходный слот Inventory (0..40) и сам предмет. */
    public record StashedItem(int slot, ItemStack stack) {
    }

    private static final class Entry {
        int lives = -1;               // -1 = не задано (берём начальное значение)
        int maxLives = -1;            // личный максимум (задаётся /livesri set выше глобального); -1 = нет
        boolean ghost;
        long ghostUntil;
        final List<StashedItem> stash = new ArrayList<>();
    }

    private final Map<UUID, Entry> entries = new HashMap<>();
    private int maxOverride = -1;

    public static LivesState get() {
        return instance;
    }

    public static void attach(ServerLevel overworld) {
        instance = overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(LivesState::new, LivesState::load), DATA_NAME);
        instance.rebuildGhostSet();
    }

    private void rebuildGhostSet() {
        GHOSTS.clear();
        for (Map.Entry<UUID, Entry> pair : this.entries.entrySet()) {
            if (pair.getValue().ghost) GHOSTS.add(pair.getKey());
        }
    }

    // ------------------------------------------------------------------
    // Запросы призрака (используются Vanish и обработчиками мобов)
    // ------------------------------------------------------------------

    public static boolean isGhost(UUID id) {
        return GHOSTS.contains(id);
    }

    /** Скрыт ли игрок как призрак (призрак + система включена + включена невидимость). */
    public static boolean isGhostHidden(UUID id) {
        return GHOSTS.contains(id) && config(RootImpactConfig.LIVES_ENABLED::get)
                && config(RootImpactConfig.LIVES_GHOST_INVISIBLE::get);
    }

    /** Игнорируют ли мобы призрака. */
    public static boolean isGhostIgnoredByMobs(UUID id) {
        return GHOSTS.contains(id) && config(RootImpactConfig.LIVES_ENABLED::get)
                && config(RootImpactConfig.LIVES_GHOST_MOBS_IGNORE::get);
    }

    /** Значение конфига; false, если конфиг ещё не загружен. */
    static boolean config(Supplier<Boolean> supplier) {
        try {
            return supplier.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Жизни
    // ------------------------------------------------------------------

    public int maxLives() {
        return this.maxOverride > 0 ? this.maxOverride : RootImpactConfig.LIVES_MAX.get();
    }

    public int getMaxOverride() {
        return this.maxOverride;
    }

    public void setMaxOverride(int value) {
        this.maxOverride = value;
        setDirty();
    }

    /** Максимум жизней КОНКРЕТНОГО игрока: не ниже глобального и не ниже личного (если админ выдал больше). */
    public int maxLives(UUID id) {
        Entry entry = this.entries.get(id);
        return Math.max(maxLives(), entry == null ? -1 : entry.maxLives);
    }

    public int startLives() {
        return Math.max(1, Math.min(RootImpactConfig.LIVES_START.get(), maxLives()));
    }

    public int getLives(UUID id) {
        Entry entry = this.entries.get(id);
        if (entry == null || entry.lives < 0) return startLives();
        // Призрак показывает 0; у живого игрока минимум 1 (запас, а не счётчик смертей)
        int floor = entry.ghost ? 0 : 1;
        return Math.max(floor, Math.min(entry.lives, maxLives(id)));
    }

    /** Устанавливает жизни, ограничивая диапазоном 0..максимум. */
    public void setLives(UUID id, int lives) {
        Entry entry = entry(id);
        int floor = entry.ghost ? 0 : 1; // у живого игрока 0/N быть не может
        entry.lives = Math.max(floor, Math.min(lives, maxLives(id)));
        setDirty();
    }

    /**
     * Устанавливает жизни, ПОДНИМАЯ личный максимум игрока, если значение выше текущего максимума
     * (используется /livesri set: 10 жизней при глобальном максимуме 7 остаются 10/10 и после призрака и рестарта).
     */
    public void setLivesExtendingMax(UUID id, int lives) {
        Entry entry = entry(id);
        int value = Math.max(entry.ghost ? 0 : 1, lives);
        if (value > maxLives(id)) entry.maxLives = value;
        entry.lives = value;
        setDirty();
    }

    /** Полный сброс игрока: жизни — начальные, призрака нет, вещей нет. */
    public void resetPlayer(UUID id) {
        this.entries.remove(id);
        GHOSTS.remove(id);
        setDirty();
    }

    // ------------------------------------------------------------------
    // Призрак
    // ------------------------------------------------------------------

    public long ghostUntil(UUID id) {
        Entry entry = this.entries.get(id);
        return entry != null && entry.ghost ? entry.ghostUntil : 0L;
    }

    public void startGhost(UUID id, long untilMillis, List<StashedItem> stash) {
        Entry entry = entry(id);
        entry.lives = 0;
        entry.ghost = true;
        entry.ghostUntil = untilMillis;
        entry.stash.clear();
        entry.stash.addAll(stash);
        GHOSTS.add(id);
        setDirty();
    }

    public void setGhostUntil(UUID id, long untilMillis) {
        Entry entry = this.entries.get(id);
        if (entry == null || !entry.ghost) return;
        entry.ghostUntil = untilMillis;
        setDirty();
    }

    public List<StashedItem> getStash(UUID id) {
        Entry entry = this.entries.get(id);
        return entry == null ? List.of() : List.copyOf(entry.stash);
    }

    /** Снимает состояние призрака и забывает изъятые вещи (вызывать ПОСЛЕ их возврата игроку). */
    public void endGhost(UUID id) {
        Entry entry = this.entries.get(id);
        if (entry == null) return;
        entry.ghost = false;
        entry.ghostUntil = 0L;
        entry.stash.clear();
        GHOSTS.remove(id);
        setDirty();
    }

    public Set<UUID> ghostIds() {
        return new HashSet<>(GHOSTS);
    }

    private Entry entry(UUID id) {
        return this.entries.computeIfAbsent(id, k -> new Entry());
    }

    // ------------------------------------------------------------------
    // Сохранение
    // ------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt("version", 2);
        tag.putInt("max_override", this.maxOverride);
        ListTag players = new ListTag();
        for (Map.Entry<UUID, Entry> pair : this.entries.entrySet()) {
            Entry entry = pair.getValue();
            CompoundTag entryTag = new CompoundTag();
            entryTag.putUUID("uuid", pair.getKey());
            entryTag.putInt("lives", entry.lives);
            entryTag.putInt("max_lives", entry.maxLives);
            entryTag.putBoolean("ghost", entry.ghost);
            entryTag.putLong("ghost_until", entry.ghostUntil);
            ListTag stash = new ListTag();
            for (StashedItem item : entry.stash) {
                if (item.stack().isEmpty()) continue;
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("slot", item.slot());
                itemTag.put("item", item.stack().save(provider));
                stash.add(itemTag);
            }
            entryTag.put("stash", stash);
            players.add(entryTag);
        }
        tag.put("players", players);
        return tag;
    }

    public static LivesState load(CompoundTag tag, HolderLookup.Provider provider) {
        LivesState state = new LivesState();
        state.maxOverride = tag.contains("max_override") ? tag.getInt("max_override") : -1;
        // Версия 1 хранила «0 = последняя жизнь» (счёт смертей); версия 2 — оставшийся запас (последняя жизнь = 1)
        boolean legacy = !tag.contains("version");
        ListTag players = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < players.size(); i++) {
            CompoundTag entryTag = players.getCompound(i);
            if (!entryTag.hasUUID("uuid")) continue;
            Entry entry = new Entry();
            entry.lives = entryTag.getInt("lives");
            entry.maxLives = entryTag.contains("max_lives") ? entryTag.getInt("max_lives") : -1;
            entry.ghost = entryTag.getBoolean("ghost");
            entry.ghostUntil = entryTag.getLong("ghost_until");
            if (legacy && !entry.ghost && entry.lives >= 0) {
                entry.lives += 1; // миграция: старое значение L означало L оставшихся смертей до призрака -> запас L+1
            }
            ListTag stash = entryTag.getList("stash", Tag.TAG_COMPOUND);
            for (int j = 0; j < stash.size(); j++) {
                CompoundTag itemTag = stash.getCompound(j);
                ItemStack.parse(provider, itemTag.get("item")).ifPresent(stack ->
                        entry.stash.add(new StashedItem(itemTag.getInt("slot"), stack)));
            }
            state.entries.put(entryTag.getUUID("uuid"), entry);
        }
        return state;
    }
}
