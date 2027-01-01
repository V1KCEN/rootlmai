package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import com.example.examplemod.rootimpact.WeightPenaltySystem;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Central Avatar movement gate, using AvatarMod's actual Category.MOVEMENT and normal action lifecycle.
 * Air Sphere is the Avatar-State-only balloon flight technique and remains exempt.
 */
public final class AvatarMovementRestriction {
    private static final String AIR_BALLOON_ID = "avatarmod:air_sphere";
    private static final AtomicBoolean WARNED = new AtomicBoolean();

    private AvatarMovementRestriction() {
    }

    /** Invoked before Avatar creates or replaces the requested active action. */
    public static boolean blocksActivation(ServerPlayer player, Object technique) {
        if (!WeightPenaltySystem.isMovementRestricted(player) || technique == null) return false;
        try {
            Object category = technique.getClass().getMethod("category").invoke(technique);
            if (!"MOVEMENT".equals(String.valueOf(category))) return false;

            Object id = technique.getClass().getMethod("id").invoke(technique);
            return !AIR_BALLOON_ID.equals(String.valueOf(id));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            warnOnce("Could not inspect Avatar technique category/id; movement activation gate failed open.", error);
            return false;
        }
    }

    /** Ends only a restricted active movement action through Avatar's public interrupt() lifecycle. */
    public static void stopActiveMovement(ServerPlayer player) {
        if (!AvatarCompat.enabled() || !WeightPenaltySystem.isMovementRestricted(player)) return;
        try {
            ClassLoader loader = AvatarMovementRestriction.class.getClassLoader();
            Class<?> manager = Class.forName("com.avatarmod.bending.BendingManager", false, loader);
            Class<?> categoryClass = Class.forName("com.avatarmod.bending.technique.Category", false, loader);
            Object movement = null;
            for (Object value : categoryClass.getEnumConstants()) {
                if ("MOVEMENT".equals(String.valueOf(value))) {
                    movement = value;
                    break;
                }
            }
            if (movement == null) return;

            Method activeAction = manager.getMethod("activeAction", ServerPlayer.class, categoryClass);
            Object action = activeAction.invoke(null, player, movement);
            if (action == null) return;

            Object technique = action.getClass().getMethod("technique").invoke(action);
            if (!blocksActivation(player, technique)) return;

            boolean finished = (boolean) action.getClass().getMethod("isFinished").invoke(action);
            if (!finished) action.getClass().getMethod("interrupt").invoke(action);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            warnOnce("Could not safely interrupt the active Avatar movement action.", error);
        }
    }

    private static void warnOnce(String message, Throwable error) {
        if (WARNED.compareAndSet(false, true)) {
            ExampleMod.LOGGER.warn("Root Impact: {} {}", message, error.toString());
        }
    }
}
