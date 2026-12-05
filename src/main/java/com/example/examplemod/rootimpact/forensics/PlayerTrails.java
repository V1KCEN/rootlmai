package com.example.examplemod.rootimpact.forensics;

import com.example.examplemod.RootImpactConfig;
import com.example.examplemod.rootimpact.lives.LivesState;
import com.example.examplemod.rootimpact.vanish.VanishState;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Следы игроков для Порошка следопыта.
 * <p>
 * Всё хранится только в оперативной памяти. На игрока — кольцевой буфер из примитивных массивов (x, y, z, время,
 * индекс измерения, флаг начала нового отрезка), ёмкость задаётся конфигом (600). Запись — раз в
 * {@code trackerSampleIntervalTicks} (20 тиков) и только если игрок сместился на {@code trackerMinDistance}
 * (0.75) блока, поэтому неподвижные игроки не пишутся. Устаревшие точки снимаются с головы буфера (O(1)),
 * постоянного обхода нет; раз в минуту удаляются буферы давно вышедших игроков. Телепортация и смена измерения
 * начинают новый отрезок, а при показе следы разных измерений не смешиваются и не соединяются.
 * Частицы показываются только применившему предмет игроку и только в ограниченном радиусе; чанки не загружаются.
 */
public class PlayerTrails {

    /** Смещение дальше этого расстояния за один шаг считается телепортацией (новый отрезок). */
    private static final double TELEPORT_DISTANCE = 48.0D;
    private static final int CLEANUP_INTERVAL_TICKS = 1200;

    /** Индексы измерений (ключ — id измерения). Количество измерений мало и ограничено. */
    private static final Map<ResourceLocation, Integer> DIMENSION_IDS = new HashMap<>();

    private static final Map<UUID, Trail> TRAILS = new HashMap<>();

    private static int dimensionId(ResourceLocation dimension) {
        return DIMENSION_IDS.computeIfAbsent(dimension, k -> DIMENSION_IDS.size());
    }

    /** Кольцевой буфер точек одного игрока. */
    private static final class Trail {
        final int capacity;
        final float[] xs, ys, zs;
        final long[] times;
        final int[] dims;
        final boolean[] segmentStart;
        int head;      // индекс самой старой точки
        int size;
        // последняя записанная позиция (для проверки смещения)
        boolean hasLast;
        double lastX, lastY, lastZ;
        int lastDim;

        Trail(int capacity) {
            this.capacity = capacity;
            this.xs = new float[capacity];
            this.ys = new float[capacity];
            this.zs = new float[capacity];
            this.times = new long[capacity];
            this.dims = new int[capacity];
            this.segmentStart = new boolean[capacity];
        }

        void add(long time, int dim, double x, double y, double z, boolean newSegment) {
            int index;
            if (size < capacity) {
                index = (head + size) % capacity;
                size++;
            } else {
                index = head;                       // буфер полон: перезаписываем самую старую точку
                head = (head + 1) % capacity;
            }
            xs[index] = (float) x;
            ys[index] = (float) y;
            zs[index] = (float) z;
            times[index] = time;
            dims[index] = dim;
            segmentStart[index] = newSegment;
        }

        /** Снимает с головы точки старше cutoff. */
        void expire(long cutoff) {
            while (size > 0 && times[head] < cutoff) {
                head = (head + 1) % capacity;
                size--;
            }
        }

        long newestTime() {
            return size == 0 ? Long.MIN_VALUE : times[(head + size - 1) % capacity];
        }

        int physical(int logicalIndexFromNewest) {
            return (head + size - 1 - logicalIndexFromNewest) % capacity;
        }
    }

    // ------------------------------------------------------------------
    // Запись
    // ------------------------------------------------------------------

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();
        int interval = RootImpactConfig.TRACKERSAMPLEINTERVALTICKS.get();
        boolean sample = tick % interval == 0;
        if (!sample && tick % CLEANUP_INTERVAL_TICKS != 0) return;

        long now = System.currentTimeMillis();
        long cutoff = now - RootImpactConfig.TRACKERTTLSECONDS.get() * 1000L;

        if (sample) {
            double minSq = RootImpactConfig.TRACKERMINDISTANCE.get() * RootImpactConfig.TRACKERMINDISTANCE.get();
            VanishState vanish = VanishState.get();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                // Скрытые (Vanish, призраки) и наблюдатели следов не оставляют
                if (player.isSpectator() || vanish.isVanished(player.getUUID())
                        || LivesState.isGhost(player.getUUID())) continue;
                record(player, now, cutoff, minSq);
            }
        }

        if (tick % CLEANUP_INTERVAL_TICKS == 0) {
            Iterator<Map.Entry<UUID, Trail>> it = TRAILS.entrySet().iterator();
            while (it.hasNext()) {
                Trail trail = it.next().getValue();
                trail.expire(cutoff);
                if (trail.size == 0) it.remove(); // нет свежих точек — память освобождается (в том числе вышедших игроков)
            }
        }
    }

    private static void record(ServerPlayer player, long now, long cutoff, double minSq) {
        int dim = dimensionId(player.level().dimension().location());
        Trail trail = TRAILS.get(player.getUUID());
        double x = player.getX(), y = player.getY(), z = player.getZ();

        boolean dimChanged = trail != null && trail.hasLast && trail.lastDim != dim;
        double distSq = trail != null && trail.hasLast
                ? (x - trail.lastX) * (x - trail.lastX) + (y - trail.lastY) * (y - trail.lastY) + (z - trail.lastZ) * (z - trail.lastZ)
                : Double.MAX_VALUE;

        if (trail != null && trail.hasLast && !dimChanged && distSq < minSq) return; // не двигался — не пишем

        if (trail == null) {
            trail = new Trail(RootImpactConfig.TRACKERMAXPOINTS.get());
            TRAILS.put(player.getUUID(), trail);
        }
        trail.expire(cutoff);
        boolean newSegment = !trail.hasLast || dimChanged || distSq > TELEPORT_DISTANCE * TELEPORT_DISTANCE;
        trail.add(now, dim, x, y, z, newSegment);
        trail.hasLast = true;
        trail.lastX = x;
        trail.lastY = y;
        trail.lastZ = z;
        trail.lastDim = dim;
    }

    public static void forget(UUID playerId) {
        // Следы вышедшего игрока ОСТАЮТСЯ до истечения срока (требование); здесь сбрасывается только «последняя позиция»,
        // чтобы после перезахода не соединять точки линией.
        Trail trail = TRAILS.get(playerId);
        if (trail != null) trail.hasLast = false;
    }

    // ------------------------------------------------------------------
    // Показ
    // ------------------------------------------------------------------

    /**
     * Показывает следы других игроков вокруг {@code user} за последние trackerTtlSeconds секунд, только ему.
     * Цвет частицы показывает возраст: от жёлтого (свежий) к синему (старый) — по цвету видно направление движения.
     *
     * @return сколько точек показано
     */
    public static int reveal(ServerPlayer user) {
        ServerLevel level = user.serverLevel();
        int userDim = dimensionId(level.dimension().location());
        long now = System.currentTimeMillis();
        long ttlMs = RootImpactConfig.TRACKERTTLSECONDS.get() * 1000L;
        long cutoff = now - ttlMs;
        double radius = RootImpactConfig.TRACKERRADIUS.get();
        double radiusSq = radius * radius;
        int maxParticles = RootImpactConfig.TRACKERMAXPARTICLES.get();

        int shown = 0;
        for (Map.Entry<UUID, Trail> entry : TRAILS.entrySet()) {
            if (entry.getKey().equals(user.getUUID())) continue;
            Trail trail = entry.getValue();
            trail.expire(cutoff);

            for (int i = 0; i < trail.size && shown < maxParticles; i++) {
                int p = trail.physical(i);
                if (trail.times[p] < cutoff) break; // дальше только более старые
                if (trail.dims[p] != userDim) continue;

                double dx = trail.xs[p] - user.getX();
                double dy = trail.ys[p] - user.getY();
                double dz = trail.zs[p] - user.getZ();
                if (dx * dx + dy * dy + dz * dz > radiusSq) continue;

                float age = Math.min(1.0F, (now - trail.times[p]) / (float) ttlMs);
                Vector3f color = new Vector3f(1.0F - 0.8F * age, 1.0F - 0.8F * age, 0.3F + 0.7F * age);
                level.sendParticles(user, new DustParticleOptions(color, 1.0F), true,
                        trail.xs[p], trail.ys[p] + 0.1D, trail.zs[p], 1, 0.0D, 0.0D, 0.0D, 0.0D);
                shown++;
            }
        }
        user.displayClientMessage(Component.literal(shown > 0
                ? "Найдено следов: " + shown
                : "Свежих следов поблизости нет"), true);
        return shown;
    }
}
