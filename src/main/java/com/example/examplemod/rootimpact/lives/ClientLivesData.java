package com.example.examplemod.rootimpact.lives;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Данные Limited Lives на стороне клиента (заполняются пакетом {@link LivesSyncPayload}). Не содержит клиентских классов. */
public final class ClientLivesData {

    private static volatile int lives;
    private static volatile int max;
    private static volatile boolean ghost;
    private static volatile long ghostEndsAtMillis;
    private static volatile Set<UUID> ghosts = Set.of();

    private ClientLivesData() {
    }

    public static void update(LivesSyncPayload payload) {
        lives = payload.lives();
        max = payload.max();
        ghost = payload.ghost();
        ghostEndsAtMillis = System.currentTimeMillis() + payload.remainingMillis();
        ghosts = new HashSet<>(payload.ghosts());
    }

    public static void reset() {
        lives = 0;
        max = 0;
        ghost = false;
        ghostEndsAtMillis = 0L;
        ghosts = Set.of();
    }

    public static int lives() {
        return lives;
    }

    public static int max() {
        return max;
    }

    public static boolean isGhost() {
        return ghost;
    }

    public static long ghostRemainingMillis() {
        return Math.max(0L, ghostEndsAtMillis - System.currentTimeMillis());
    }

    /** Является ли сущность призраком (клиент знает список только если сам призрак). */
    public static boolean isGhostEntity(UUID id) {
        return ghosts.contains(id);
    }
}
