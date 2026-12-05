package com.example.examplemod.rootimpact.forensics;

import com.example.examplemod.RootImpactConfig;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Журнал событий для Порошка-проявителя. Только оперативная память (при перезапуске обнуляется).
 * <p>
 * Структура: индекс по блоку (измерение + позиция) -> очередь событий этого блока, плюс одна общая очередь в порядке
 * добавления. Оба списка упорядочены по времени, поэтому устаревшие события снимаются с головы за O(1) без периодического
 * сканирования всего журнала. Лимиты: событий на блок ({@code fingerprintMaxPerBlock}) и всего
 * ({@code fingerprintMaxTotal}). Событие хранит только UUID, ник, время, тип, id предмета/блока и количество — без ItemStack и NBT.
 * Журнал используется только с серверного потока.
 */
public final class InteractionLog {

    public enum Type {OPEN, OPEN_UNCHANGED, PUT, TAKE, USE, PLACE, BREAK}

    public record Key(ResourceKey<Level> dimension, long pos) {
    }

    public static final class Entry {
        public final long time;
        public final UUID player;
        public final String name;
        public Type type;
        /** id предмета (PUT/TAKE) или блока (PLACE/BREAK); для остальных типов пусто. */
        public final String id;
        public final int count;
        final Key key;
        boolean removed;

        Entry(long time, UUID player, String name, Type type, String id, int count, Key key) {
            this.time = time;
            this.player = player;
            this.name = name;
            this.type = type;
            this.id = id;
            this.count = count;
            this.key = key;
        }
    }

    public static final InteractionLog INSTANCE = new InteractionLog();

    private final Map<Key, ArrayDeque<Entry>> byBlock = new HashMap<>();
    private final ArrayDeque<Entry> global = new ArrayDeque<>();
    private int live;

    private InteractionLog() {
    }

    private static long ttlMs() {
        return RootImpactConfig.FINGERPRINTTTLSECONDS.get() * 1000L;
    }

    public Entry add(Key key, UUID player, String name, Type type, String id, int count) {
        long now = System.currentTimeMillis();
        expire(now);

        ArrayDeque<Entry> block = this.byBlock.computeIfAbsent(key, k -> new ArrayDeque<>());
        int perBlock = RootImpactConfig.FINGERPRINTMAXPERBLOCK.get();
        while (block.size() >= perBlock) {
            Entry old = block.pollFirst();
            old.removed = true; // останется в общей очереди «мёртвой» записью до достижения головы
            this.live--;
        }

        Entry entry = new Entry(now, player, name, type, id, count, key);
        block.addLast(entry);
        this.global.addLast(entry);
        this.live++;

        expire(now); // общий лимит
        return entry;
    }

    /** События блока за срок хранения, самые свежие первыми. */
    public List<Entry> query(Key key) {
        long cutoff = System.currentTimeMillis() - ttlMs();
        ArrayDeque<Entry> block = this.byBlock.get(key);
        List<Entry> result = new ArrayList<>();
        if (block == null) return result;
        Iterator<Entry> it = block.descendingIterator();
        while (it.hasNext()) {
            Entry entry = it.next();
            if (entry.time < cutoff) break; // дальше только старше
            result.add(entry);
        }
        return result;
    }

    /** Снимает устаревшие события и события сверх общего лимита (только с головы очереди). */
    public void expire(long now) {
        long cutoff = now - ttlMs();
        int maxTotal = RootImpactConfig.FINGERPRINTMAXTOTAL.get();
        while (!this.global.isEmpty()) {
            Entry head = this.global.peekFirst();
            if (head.removed) {
                this.global.pollFirst();
                continue;
            }
            if (head.time >= cutoff && this.live <= maxTotal) break;

            this.global.pollFirst();
            ArrayDeque<Entry> block = this.byBlock.get(head.key);
            if (block != null) {
                if (block.peekFirst() == head) block.pollFirst(); else block.remove(head);
                if (block.isEmpty()) this.byBlock.remove(head.key);
            }
            head.removed = true;
            this.live--;
        }
    }

    public int size() {
        return this.live;
    }
}
