package com.example.examplemod.rootimpact.compat.avatar;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps Avatar State's nine ability slots independent from the normal ability slots.
 *
 * <p>AvatarMod serializes BendingData.settings in its existing BendingData codec and copies that map when player data is
 * transferred. The three private keys below therefore survive normal saves, reconnects and respawns without introducing
 * a second player-data system.</p>
 *
 * <p>All AvatarMod access is reflective so ROOT IMPACT remains loadable without Avatar: Bending Arts.</p>
 */
public final class AvatarLoadoutStore {
    private static final int SLOT_COUNT = 9;

    private static final String NORMAL_SLOTS_KEY = "rootimpact:avatar_state.normal_slots";
    private static final String AVATAR_SLOTS_KEY = "rootimpact:avatar_state.avatar_slots";
    private static final String ACTIVE_KEY = "rootimpact:avatar_state.active";
    private static final String FORMAT_PREFIX = "v1;";

    private static volatile Access access;
    private static final Set<UUID> PENDING_ENTRIES = ConcurrentHashMap.newKeySet();

    private AvatarLoadoutStore() {
    }

    /** Records whether this invocation is a real inactive-to-active transition (enter() can early-return when active). */
    public static void beforeEnter(ServerPlayer player) {
        AvatarBridge bridge = AvatarCompat.bridge();
        if (bridge == null) return;

        try {
            PENDING_ENTRIES.remove(player.getUUID());
            if (!bridge.avatarStateActive(player)) {
                PENDING_ENTRIES.add(player.getUUID());
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            AvatarCompat.fail("проверка перехода в Avatar State", e);
        }
    }

    /** Called at the successful tail of AvatarState.enter, after AvatarMod captured its normal session snapshot. */
    public static void afterEnter(ServerPlayer player) {
        if (!PENDING_ENTRIES.remove(player.getUUID())) return;
        AvatarBridge bridge = AvatarCompat.bridge();
        if (bridge == null) return;

        try {
            // Avoid touching slots if another integration cancelled entry or the player was already in a session.
            if (!bridge.avatarStateActive(player)) return;

            Object data = bridge.data(player);
            Map<String, String> settings = settings(data);

            // AvatarState.enter only snapshots slots; it does not change BendingData.slots before returning.
            String normal = encode(readSlots(data));
            settings.put(NORMAL_SLOTS_KEY, normal);

            String avatar = settings.get(AVATAR_SLOTS_KEY);
            Object[] avatarSlots = decode(avatar);
            if (avatarSlots == null) {
                // First use: Avatar State starts with the player's existing configuration.
                avatar = normal;
                settings.put(AVATAR_SLOTS_KEY, avatar);
                avatarSlots = decode(normal);
            }

            settings.put(ACTIVE_KEY, "1");
            writeSlots(data, avatarSlots);
            bridge.markDirty(player);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            AvatarCompat.fail("сохранение раскладки Avatar State при входе", e);
        }
    }

    /** Called before AvatarState.end restores Session.slots. */
    public static void beforeEnd(ServerPlayer player) {
        AvatarBridge bridge = AvatarCompat.bridge();
        if (bridge == null) return;

        try {
            Object data = bridge.data(player);
            Map<String, String> settings = settings(data);
            if (!"1".equals(settings.get(ACTIVE_KEY))) return;

            // Capture the active Avatar State arrangement before AvatarMod overwrites BendingData.slots.
            settings.put(AVATAR_SLOTS_KEY, encode(readSlots(data)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            AvatarCompat.fail("сохранение раскладки Avatar State при выходе", e);
        }
    }

    /** Called on every return path from AvatarState.end, including its no-session early return. */
    public static void afterEnd(ServerPlayer player) {
        AvatarBridge bridge = AvatarCompat.bridge();
        if (bridge == null) return;

        try {
            Object data = bridge.data(player);
            Map<String, String> settings = settings(data);
            if (!"1".equals(settings.get(ACTIVE_KEY))) return;

            Object[] normalSlots = decode(settings.get(NORMAL_SLOTS_KEY));
            if (normalSlots != null) {
                // Enforce the durable normal snapshot even if another path discarded the native Session.
                writeSlots(data, normalSlots);
            }

            settings.remove(ACTIVE_KEY);
            bridge.markDirty(player);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            AvatarCompat.fail("восстановление обычной раскладки Avatar State", e);
        }
    }

    /**
     * Recovers a session whose in-memory AvatarState.Session was lost (disconnect, death or server restart).
     *
     * @param force true for logout, when the old connection is definitely ending; false for join/respawn, where an
     *              Avatar State session may legitimately still exist for this UUID.
     */
    public static void recoverInterrupted(ServerPlayer player, boolean force) {
        AvatarBridge bridge = AvatarCompat.bridge();
        if (bridge == null) return;

        try {
            if (!force && bridge.avatarStateActive(player)) return;

            Object data = bridge.data(player);
            Map<String, String> settings = settings(data);
            if (!"1".equals(settings.get(ACTIVE_KEY))) {
                if (force) removeNativeSession(player);
                return;
            }

            String current = encode(readSlots(data));
            String normal = settings.get(NORMAL_SLOTS_KEY);

            // A session removed by AvatarState.tick does not restore slots. At this point BendingData still contains
            // the active arrangement, so preserve it before restoring the independent normal arrangement.
            if (normal != null) {
                settings.put(AVATAR_SLOTS_KEY, current);
                Object[] normalSlots = decode(normal);
                if (normalSlots != null) {
                    writeSlots(data, normalSlots);
                }
            } else {
                // Defensive fallback for partially written/older data: do not replace the only available arrangement.
                settings.put(NORMAL_SLOTS_KEY, current);
                settings.putIfAbsent(AVATAR_SLOTS_KEY, current);
            }

            settings.remove(ACTIVE_KEY);
            if (force) {
                // No client remains to synchronize; avoid recreating AvatarMod's per-player runtime after disconnect.
                removeNativeSession(player);
            } else {
                bridge.markDirty(player);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            AvatarCompat.fail("восстановление прерванной сессии Avatar State", e);
        } finally {
            if (force) PENDING_ENTRIES.remove(player.getUUID());
        }
    }

    private static String encode(Object[] slots) throws ReflectiveOperationException {
        Access a = access();
        StringBuilder encoded = new StringBuilder(FORMAT_PREFIX);
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (i > 0) encoded.append(',');
            Object technique = slots[i];
            if (technique != null) {
                Object id = a.techniqueId.invoke(technique);
                if (id == null) throw new IllegalStateException("Avatar technique returned a null identifier");
                encoded.append(id);
            }
        }
        return encoded.toString();
    }

    /** Returns null for absent or malformed data; unknown technique IDs become empty slots. */
    private static Object[] decode(String encoded) throws ReflectiveOperationException {
        if (encoded == null || !encoded.startsWith(FORMAT_PREFIX)) return null;

        String[] ids = encoded.substring(FORMAT_PREFIX.length()).split(",", -1);
        if (ids.length != SLOT_COUNT) return null;

        Access a = access();
        Object[] slots = new Object[SLOT_COUNT];
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (ids[i].isEmpty()) continue;

            ResourceLocation id;
            try {
                id = ResourceLocation.parse(ids[i]);
            } catch (RuntimeException invalidId) {
                return null;
            }

            Object technique = a.techniqueById.invoke(null, id);
            // If an ability was removed by an AvatarMod update, leave that slot empty rather than breaking recovery.
            slots[i] = technique;
        }
        return slots;
    }

    private static Object[] readSlots(Object data) throws ReflectiveOperationException {
        Access a = access();
        Object[] slots = new Object[SLOT_COUNT];
        for (int i = 0; i < SLOT_COUNT; i++) {
            slots[i] = a.slot.invoke(data, i);
        }
        return slots;
    }

    private static void writeSlots(Object data, Object[] slots) throws ReflectiveOperationException {
        Access a = access();

        // Clear first so swaps cannot cause BendingData.setSlot() to discard a technique still needed by a later slot.
        for (int i = 0; i < SLOT_COUNT; i++) {
            a.setSlot.invoke(data, new Object[]{i, null});
        }
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (slots[i] != null) {
                a.setSlot.invoke(data, new Object[]{i, slots[i]});
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> settings(Object data) throws ReflectiveOperationException {
        Object value = access().settings.get(data);
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalStateException("Avatar BendingData.settings is not a map");
        }
        return (Map<String, String>) map;
    }

    private static Access access() throws ReflectiveOperationException {
        Access current = access;
        if (current != null) return current;

        synchronized (AvatarLoadoutStore.class) {
            current = access;
            if (current != null) return current;

            ClassLoader loader = AvatarLoadoutStore.class.getClassLoader();
            Class<?> dataClass = Class.forName("com.avatarmod.bending.BendingData", false, loader);
            Class<?> techniqueClass = Class.forName("com.avatarmod.bending.technique.Technique", false, loader);
            Class<?> techniquesClass = Class.forName("com.avatarmod.bending.technique.Techniques", false, loader);

            int avatarSlotCount = dataClass.getField("SLOT_COUNT").getInt(null);
            if (avatarSlotCount != SLOT_COUNT) {
                throw new IllegalStateException("Unsupported AvatarMod slot count: " + avatarSlotCount);
            }

            Field settingsField = dataClass.getDeclaredField("settings");
            settingsField.setAccessible(true);
            if (!Map.class.isAssignableFrom(settingsField.getType())) {
                throw new NoSuchFieldException("BendingData.settings is not a Map");
            }

            Class<?> stateClass = Class.forName("com.avatarmod.bending.avatar.AvatarState", false, loader);
            Field sessionsField = stateClass.getDeclaredField("SESSIONS");
            sessionsField.setAccessible(true);
            if (!Map.class.isAssignableFrom(sessionsField.getType())) {
                throw new NoSuchFieldException("AvatarState.SESSIONS is not a Map");
            }

            current = new Access(
                    settingsField,
                    sessionsField,
                    dataClass.getMethod("slot", int.class),
                    dataClass.getMethod("setSlot", int.class, techniqueClass),
                    techniqueClass.getMethod("id"),
                    techniquesClass.getMethod("get", ResourceLocation.class));
            access = current;
            return current;
        }
    }

    @SuppressWarnings("unchecked")
    private static void removeNativeSession(ServerPlayer player) throws ReflectiveOperationException {
        Object sessions = access().sessions.get(null);
        if (!(sessions instanceof Map<?, ?> map)) {
            throw new IllegalStateException("AvatarState.SESSIONS is not a map");
        }
        ((Map<Object, Object>) map).remove(player.getUUID());
    }

    private record Access(Field settings, Field sessions, Method slot, Method setSlot, Method techniqueId,
                          Method techniqueById) {
    }
}
