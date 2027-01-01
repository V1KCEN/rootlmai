package com.example.examplemod.rootimpact.compat.avatar;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Runs {@link KohDialogue} inside Avatar's KohEntity (avatarmod 0.1.0, reflection on Avatar's own member names).
 * Emotion, provocation and Composure stay Avatar's. Server thread only; state is per Koh and per player.
 */
public final class KohDialogueHooks {
    private static final byte DORMANT = 0, AUDIENCE = 1, WITHDRAWN = 5;
    /** Same pause Avatar gives a player after its own goodbye. */
    private static final long LEFT_ALONE = 1200L;
    private static final String KEY = "koh.examplemod.";

    private static final Map<Entity, Map<UUID, KohDialogue>> SESSIONS = new WeakHashMap<>();
    private static final Map<UUID, Long> BORED_UNTIL = new HashMap<>();
    private static boolean active;
    /** Non-zero only while ROOT IMPACT deliberately queues one of its own dialogue lines. */
    private static final ThreadLocal<Integer> CUSTOM_SPEECH_DEPTH = ThreadLocal.withInitial(() -> 0);

    static void register() {
        if (!KohMixinPlugin.applied()) {
            try {
                Class.forName("com.avatarmod.entity.koh.KohEntity", false, KohDialogueHooks.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                AvatarCompat.fail("Koh dialogue", e);
            }
        }
        if (!KohMixinPlugin.applied()) {
            AvatarCompat.fail("Koh dialogue", new IllegalStateException("mixin not applied, original Koh stays"));
            return;
        }
        active = true;
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> forget(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) forget(player.getUUID());
        });
    }

    private static void forget(UUID player) {
        SESSIONS.values().forEach(sessions -> sessions.remove(player));
    }

    /** Central gate for all custom lines: audience mode and Avatar's exact Composure.shown() condition are mandatory. */
    public static boolean chat(Object koh, ServerPlayer player, String message) {
        if (!active) return false;
        try {
            Entity entity = (Entity) koh;
            if ((byte) call(koh, "mode") != AUDIENCE) return false;

            Map<UUID, KohDialogue> sessions = SESSIONS.get(entity);
            KohDialogue session = sessions == null ? null : sessions.get(player.getUUID());
            if (session == null) return false;

            // Do not call watch(): Avatar owns periodic sampling. shown() uses the same emotion >= 1.0 threshold.
            Object composure = get(koh, "gaze");
            if (composure != null && (boolean) call(composure, "shown")) return false;

            long now = entity.level().getGameTime();
            if (BORED_UNTIL.getOrDefault(player.getUUID(), 0L) > now && KohDialogue.isRequest(message)) {
                say(koh, "bored");
                return true;
            }

            // Initial, answer, follow-up, and riddle paths all pass through this same check.
            apply(koh, player, session.hear(message));
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("Koh dialogue", e);
            return false;
        }
    }

    /**
     * Suppress every Avatar-authored line while the integration is active. The original challenge/farewell
     * pools are replaced with ROOT IMPACT variants rather than silently dropping those two interactions.
     */
    public static boolean suppressDefaultSpeech(Object koh, Component line) {
        if (!active || CUSTOM_SPEECH_DEPTH.get() > 0) return false;
        try {
            if (line.getContents() instanceof TranslatableContents translatable) {
                String key = translatable.getKey();
                if (key.startsWith("koh.avatarmod.challenge.")) say(koh, "challenge");
                else if (key.startsWith("koh.avatarmod.farewell.")) say(koh, "farewell");
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("Koh speech filter", e);
        }
        return true;
    }

    /** Avatar has just queued its own introduction: ours replaces it, and its warning grace follows ours. */
    public static void awaken(Object koh, ServerPlayer player) {
        if (!active) return;
        try {
            ((Collection<?>) get(koh, "speech")).clear();
            set(koh, "speechFree", ((Entity) koh).level().getGameTime());
            session(koh, player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("Koh introduction", e);
        }
    }

    /** Goodbye, silence, combat and withdrawal all leave the audience mode. */
    public static void modeChanged(Object koh, byte mode) {
        if (active && mode != AUDIENCE) SESSIONS.remove((Entity) koh);
    }

    private static KohDialogue session(Object koh, ServerPlayer player) throws ReflectiveOperationException {
        Map<UUID, KohDialogue> sessions = SESSIONS.computeIfAbsent((Entity) koh, key -> new HashMap<>());
        KohDialogue session = sessions.get(player.getUUID());
        if (session == null) {
            session = new KohDialogue(player.getRandom().nextInt(KohDialogue.RIDDLES.size()),
                    1 + player.getRandom().nextInt(3),
                    player.getRandom().nextInt(5), player.getRandom().nextInt(5));
            sessions.put(player.getUUID(), session);
            say(koh, "intro",
                    Component.translatable(KEY + "choice.answers." + session.answerChoiceIndex()),
                    Component.translatable(KEY + "choice.fight." + session.fightChoiceIndex()));
        }
        return session;
    }

    private static boolean apply(Object koh, ServerPlayer player, KohDialogue.Reply reply)
            throws ReflectiveOperationException {
        if (reply.effect() == KohDialogue.Effect.PASS) return false;
        Entity entity = (Entity) koh;
        long now = entity.level().getGameTime();
        Object talk = call(koh, "talk", player);
        set(talk, "lastSpoke", now);
        if ((boolean) call(koh, "leaningAt", player)) {
            set(talk, "asking", false);
            set(koh, "leanUntil", Math.min((long) get(koh, "leanUntil"), now + 20));
        }
        for (String line : reply.lines()) {
            if (line.equals("topic.end_portal")) sayStronghold(koh, player);
            else say(koh, line);
        }
        switch (reply.effect()) {
            case FIGHT -> call(koh, "startFight", player);
            case CHALLENGE -> {
                say(koh, "challenge");
                call(koh, "startFight", player);
            }
            case FAREWELL -> {
                say(koh, "farewell");
                leave(koh, player, now);
            }
            case END -> {
                BORED_UNTIL.values().removeIf(until -> until <= now);
                BORED_UNTIL.put(player.getUUID(), now + LEFT_ALONE);
                // Koh stays up while he still holds an audience with someone else.
                if (SESSIONS.getOrDefault(entity, Map.of()).values().stream()
                        .allMatch(other -> other.state() == KohDialogue.State.FINISHED)) {
                    leave(koh, player, now);
                }
            }
            default -> {}
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static void leave(Object koh, ServerPlayer player, long now) throws ReflectiveOperationException {
        set(koh, "leanUntil", 0L);
        ((Map<UUID, Long>) get(koh, "leftAlone")).put(player.getUUID(), now + LEFT_ALONE);
        call(koh, "setMode", DORMANT);
    }

    /** Nearest stronghold (not the portal room) to the player's Overworld respawn point, else world spawn. */
    private static void sayStronghold(Object koh, ServerPlayer player) throws ReflectiveOperationException {
        MinecraftServer server = player.getServer();
        ServerLevel overworld = server.overworld();
        BlockPos origin = player.getRespawnPosition() != null && player.getRespawnDimension() == Level.OVERWORLD
                ? player.getRespawnPosition() : overworld.getSharedSpawnPos();
        BlockPos found = overworld.findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, origin, 100, false);
        if (found == null) say(koh, "topic.end_portal.unknown");
        else say(koh, "topic.end_portal", found.getX(), found.getZ());
    }

    private static void say(Object koh, String key, Object... args) throws ReflectiveOperationException {
        int depth = CUSTOM_SPEECH_DEPTH.get();
        CUSTOM_SPEECH_DEPTH.set(depth + 1);
        try {
            call(koh, "say", Component.translatable(KEY + key, args));
        } finally {
            if (depth == 0) CUSTOM_SPEECH_DEPTH.remove();
            else CUSTOM_SPEECH_DEPTH.set(depth);
        }
    }

    private static Field field(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Object get(Object owner, String name) throws ReflectiveOperationException {
        return field(owner, name).get(owner);
    }

    private static void set(Object owner, String name, Object value) throws ReflectiveOperationException {
        field(owner, name).set(owner, value);
    }

    /** By name and arity; say(Component) is told apart from say(Component, ServerPlayer, Component) by arity. */
    private static Object call(Object owner, String name, Object... args) throws ReflectiveOperationException {
        for (Method method : owner.getClass().getDeclaredMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                method.setAccessible(true);
                return method.invoke(owner, args);
            }
        }
        throw new NoSuchMethodException(owner.getClass().getName() + "." + name);
    }

    private KohDialogueHooks() {}
}
