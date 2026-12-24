package com.example.examplemod.rootimpact.compat.avatar;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Server side of Raava's deterministic selection. Avatar members are reached by reflection (avatarmod 0.1.0
 * SpiritEntity); they are Avatar's own names, so Connector does not remap them. All state is server-thread only.
 */
public final class RaavaSelectionHooks {
    private static final String ENTITY = "com.avatarmod.entity.SpiritEntity";

    /** Weak keys: a removed spirit drops its window. Values hold only UUIDs. */
    private static final Map<Entity, RaavaSelection.Window<UUID>> WINDOWS = new WeakHashMap<>();
    private static boolean active;

    static void register() {
        if (!RaavaMixinPlugin.applied()) {
            // Also loads the class if it was not loaded yet, which applies the mixin.
            try {
                Class.forName(ENTITY, false, RaavaSelectionHooks.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                AvatarCompat.fail("Raava selection", e);
            }
        }
        if (!RaavaMixinPlugin.applied()) {
            AvatarCompat.fail("Raava selection", new IllegalStateException("mixin not applied, original selection stays"));
            return;
        }
        active = true;
        NeoForge.EVENT_BUS.addListener(RaavaSelectionHooks::onTick);
    }

    /** True: Avatar's random roll must not run. */
    public static boolean suppressRandomChoice() {
        return active;
    }

    /** @return true if the message was taken as an application and Avatar must not process it further */
    public static boolean onHear(Object spirit, ServerPlayer player, String message) {
        if (!active || !RaavaSelection.isRequest(message)) return false;
        try {
            Entity entity = (Entity) spirit;
            if (!isRaava(spirit) || !free(spirit) || !player.isAlive() || trust(spirit, player) < RaavaSelection.MIN_TRUST
                    || !(boolean) call(spirit, "hears", player) || !eligible(spirit, player)) {
                return false;
            }
            WINDOWS.computeIfAbsent(entity, key -> new RaavaSelection.Window<>(key.level().getGameTime()))
                    .add(player.getUUID());
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("Raava application", e);
            return false;
        }
    }

    private static void onTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        RaavaSelection.Window<UUID> window = WINDOWS.get(entity);
        if (window == null || entity.level().isClientSide()) return;
        long now = entity.level().getGameTime();
        if (!window.due(now)) return;
        WINDOWS.remove(entity);
        if (window.stale(now) || entity.isRemoved()) return;
        try {
            if (!free(entity)) return;
            UUID id = window.winner(applicant -> {
                ServerPlayer player = entity.getServer().getPlayerList().getPlayer(applicant);
                try {
                    return player != null && eligible(entity, player) ? trust(entity, player) : Integer.MIN_VALUE;
                } catch (ReflectiveOperationException e) {
                    AvatarCompat.fail("Raava eligibility", e);
                    return Integer.MIN_VALUE;
                }
            });
            if (id != null) choose(entity, entity.getServer().getPlayerList().getPlayer(id));
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("Raava selection", e);
        }
    }

    /** The same announcement and call that the end of SpiritEntity.consider makes. */
    private static void choose(Entity spirit, ServerPlayer player) throws ReflectiveOperationException {
        Object talk = call(spirit, "talk", player);
        Object kind = field(spirit, "kind");
        Class<?> pool = Class.forName("com.avatarmod.spirit.SpiritMind$Pool", false, spirit.getClass().getClassLoader());
        Object chosen = pool.getField("CHOSEN").get(null);
        Object line = call(talk, "line", kind, chosen, ((net.minecraft.world.entity.LivingEntity) spirit).getRandom(),
                new Object[]{player.getDisplayName()});
        call(spirit, "say", line);
        call(spirit, "choose", player);
    }

    private static boolean isRaava(Object spirit) throws ReflectiveOperationException {
        return (boolean) call(field(spirit, "kind"), "light");
    }

    /** Not leaving, attacking, choosing or fighting. */
    private static boolean free(Object spirit) throws ReflectiveOperationException {
        return !(boolean) field(spirit, "gone") && field(spirit, "attack") == null && field(spirit, "target") == null;
    }

    private static boolean eligible(Object spirit, ServerPlayer player) throws ReflectiveOperationException {
        return (boolean) call(spirit, "mayHost", player) && (boolean) call(spirit, "reachable", player);
    }

    private static int trust(Object spirit, ServerPlayer player) throws ReflectiveOperationException {
        Object talk = call(spirit, "talk", player);
        return talk.getClass().getField("regard").getInt(talk);
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    /** Lookup by name and arity: parameter types are remapped Minecraft classes, and these names are unique. */
    private static Object call(Object owner, String name, Object... args) throws ReflectiveOperationException {
        for (Method method : owner.getClass().getDeclaredMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                method.setAccessible(true);
                return method.invoke(owner, args);
            }
        }
        throw new NoSuchMethodException(owner.getClass().getName() + "." + name);
    }

    private RaavaSelectionHooks() {}
}
