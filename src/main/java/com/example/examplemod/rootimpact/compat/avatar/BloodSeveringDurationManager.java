package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Persists Bloodbending severing deadlines against Overworld game time.
 * Avatar 0.4.0's inspected severing method only sets the severed flag and disables combat mode;
 * it does not remove bending elements or ElementProgress, so those progression records are left untouched.
 */
public final class BloodSeveringDurationManager {
    public static final long DURATION_TICKS = 72_000L;
    private static final String DATA_NAME = ExampleMod.MODID + "_blood_severing";
    private static final AtomicBoolean WARNED = new AtomicBoolean();

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (!AvatarCompat.enabled()) return;

        MinecraftServer server = event.getServer();
        Data data = data(server.overworld());
        if (data.entries.isEmpty()) return;

        long now = server.overworld().getGameTime();
        for (Map.Entry<UUID, SeveringEntry> item : new ArrayList<>(data.entries.entrySet())) {
            SeveringEntry entry = item.getValue();
            if (now < entry.expiresAt()) continue;

            ServerPlayer player = server.getPlayerList().getPlayer(item.getKey());
            if (player == null) {
                // Keep the expired deadline until the player logs in; game time has continued while offline.
                continue;
            }
            if (restoreIfStillSevered(player, entry)) {
                data.remove(item.getKey());
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (AvatarCompat.enabled() && event.getEntity() instanceof ServerPlayer player) {
            reconcile(player);
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (AvatarCompat.enabled() && event.getEntity() instanceof ServerPlayer player) {
            reconcile(player);
        }
    }

    /** Refreshes an active timer without replacing the state captured before its first application. */
    public static void refreshExisting(ServerPlayer player) {
        try {
            Data saved = data(player.getServer().overworld());
            SeveringEntry entry = saved.entries.get(player.getUUID());
            if (entry == null) return;

            long now = player.getServer().overworld().getGameTime();
            if (now >= entry.expiresAt()) {
                if (restoreIfStillSevered(player, entry)) {
                    saved.remove(player.getUUID());
                }
            } else {
                saved.put(player.getUUID(), new SeveringEntry(now + DURATION_TICKS,
                        entry.previousSevered(), entry.previousCombatMode()));
            }
        } catch (RuntimeException | LinkageError error) {
            warnOnce("Could not refresh a Bloodbending severing timer.", error);
        }
    }

    /** Called immediately before Avatar's successful setSevered(true) call. */
    public static void recordNewSevering(ServerPlayer player) {
        try {
            Data saved = data(player.getServer().overworld());
            long now = player.getServer().overworld().getGameTime();
            SeveringEntry existing = saved.entries.get(player.getUUID());

            if (existing != null && now < existing.expiresAt()) {
                // Preserve the original pre-severing state and refresh one deadline; never stack effects.
                saved.put(player.getUUID(), new SeveringEntry(now + DURATION_TICKS,
                        existing.previousSevered(), existing.previousCombatMode()));
                return;
            }
            if (existing != null) {
                if (!restoreIfStillSevered(player, existing)) return;
                saved.remove(player.getUUID());
            }

            Object bending = bendingData(player);
            boolean previousSevered = booleanValue(bending, "severed");
            // Do not invent a reversible state for a legacy/permanent severing with no saved snapshot.
            if (previousSevered) return;

            boolean previousCombatMode = booleanValue(bending, "inCombatMode");
            saved.put(player.getUUID(), new SeveringEntry(now + DURATION_TICKS,
                    previousSevered, previousCombatMode));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            warnOnce("Could not persist a newly applied Bloodbending severing timer.", error);
        }
    }

    /** Called after the optional mixin target is loaded; reports whether both duration hooks landed. */
    public static void audit() {
        Boolean verified = AvatarSeveringMixinPlugin.durationVerified();
        if (verified == null || !verified) {
            ExampleMod.LOGGER.warn("Root Impact: temporary Bloodbending severing is NOT verified: {}",
                    AvatarSeveringMixinPlugin.durationDetail() == null
                            ? "BendingSeveringDurationMixin did not run" : AvatarSeveringMixinPlugin.durationDetail());
        } else {
            ExampleMod.LOGGER.info("Root Impact: Bloodbending severing duration hook verified ({} ticks).", DURATION_TICKS);
        }
    }

    private static void reconcile(ServerPlayer player) {
        try {
            Data saved = data(player.getServer().overworld());
            long now = player.getServer().overworld().getGameTime();
            SeveringEntry entry = saved.entries.get(player.getUUID());
            if (entry == null) return;

            if (now >= entry.expiresAt()) {
                if (restoreIfStillSevered(player, entry)) {
                    saved.remove(player.getUUID());
                }
                return;
            }

            // Reassert only the active severed flag after death/respawn or relog. Progression is not rewritten.
            Object bending = bendingData(player);
            if (!booleanValue(bending, "severed")) setBoolean(bending, "setSevered", true);
            invokeStatic("com.avatarmod.bending.BendingManager", "setCombatMode",
                    new Class<?>[]{ServerPlayer.class, boolean.class}, player, false);
            invokeStatic("com.avatarmod.bending.BendingManager", "markDirty",
                    new Class<?>[]{ServerPlayer.class}, player);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            warnOnce("Could not reconcile Bloodbending severing after login/respawn.", error);
        }
    }

    private static boolean restoreIfStillSevered(ServerPlayer player, SeveringEntry entry) {
        try {
            Object bending = bendingData(player);
            // An external/admin action may already have cleared or replaced the effect. Do not overwrite it.
            if (!booleanValue(bending, "severed")) return true;

            setBoolean(bending, "setSevered", entry.previousSevered());
            if (!booleanValue(bending, "inCombatMode") && entry.previousCombatMode()) {
                invokeStatic("com.avatarmod.bending.BendingManager", "setCombatMode",
                        new Class<?>[]{ServerPlayer.class, boolean.class}, player, true);
            }
            invokeStatic("com.avatarmod.bending.BendingManager", "markDirty",
                    new Class<?>[]{ServerPlayer.class}, player);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            warnOnce("Could not restore a player's previous Bloodbending state.", error);
            return false;
        }
    }

    private static Object bendingData(ServerPlayer player) throws ReflectiveOperationException {
        Class<?> dataClass = Class.forName("com.avatarmod.bending.BendingData", false,
                BloodSeveringDurationManager.class.getClassLoader());
        return dataClass.getMethod("get", Player.class).invoke(null, player);
    }

    private static boolean booleanValue(Object target, String method) throws ReflectiveOperationException {
        return (boolean) target.getClass().getMethod(method).invoke(target);
    }

    private static void setBoolean(Object target, String method, boolean value) throws ReflectiveOperationException {
        target.getClass().getMethod(method, boolean.class).invoke(target, value);
    }

    private static void invokeStatic(String className, String method, Class<?>[] parameterTypes, Object... args)
            throws ReflectiveOperationException {
        Class<?> type = Class.forName(className, false, BloodSeveringDurationManager.class.getClassLoader());
        Method target = type.getMethod(method, parameterTypes);
        target.invoke(null, args);
    }

    private static Data data(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Data::new, Data::load), DATA_NAME);
    }

    private static void warnOnce(String message, Throwable error) {
        if (WARNED.compareAndSet(false, true)) {
            ExampleMod.LOGGER.error("Root Impact: {} {}", message, error.toString());
        }
    }

    private record SeveringEntry(long expiresAt, boolean previousSevered, boolean previousCombatMode) {
    }

    private static final class Data extends SavedData {
        private final Map<UUID, SeveringEntry> entries = new HashMap<>();

        private void put(UUID player, SeveringEntry entry) {
            entries.put(player, entry);
            setDirty();
        }

        private void remove(UUID player) {
            if (entries.remove(player) != null) setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
            ListTag list = new ListTag();
            for (Map.Entry<UUID, SeveringEntry> item : entries.entrySet()) {
                CompoundTag saved = new CompoundTag();
                saved.putUUID("uuid", item.getKey());
                saved.putLong("expires_at", item.getValue().expiresAt());
                saved.putBoolean("previous_severed", item.getValue().previousSevered());
                saved.putBoolean("previous_combat_mode", item.getValue().previousCombatMode());
                list.add(saved);
            }
            tag.put("entries", list);
            return tag;
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider provider) {
            Data data = new Data();
            ListTag list = tag.getList("entries", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag saved = list.getCompound(i);
                if (!saved.hasUUID("uuid")) continue;
                data.entries.put(saved.getUUID("uuid"), new SeveringEntry(
                        saved.getLong("expires_at"),
                        saved.getBoolean("previous_severed"),
                        saved.getBoolean("previous_combat_mode")));
            }
            return data;
        }
    }
}
