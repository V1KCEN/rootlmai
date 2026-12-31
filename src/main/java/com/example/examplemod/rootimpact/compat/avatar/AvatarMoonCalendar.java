package com.example.examplemod.rootimpact.compat.avatar;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.fml.ModList;

/**
 * Optional adapter for the Full Moon Calendar. AvatarMod 0.4.0.1's Bloodbending.fullMoon(Level)
 * is not a pure phase query: it returns true unconditionally when its bloodbendingNeedsTheFullMoon
 * config is disabled. The calendar therefore mirrors the verified phase/time predicate from that
 * method, using Level.getMoonPhase(), which is the same world-backed phase value AvatarMod reads.
 * No Avatar class is referenced, so this adapter is safe when AvatarMod is absent.
 */
public final class AvatarMoonCalendar {
    public enum Status {
        AVATAR_MISSING, WORLD_MISSING, LUNAR_CYCLE_UNAVAILABLE, FULL_MOON_TONIGHT, DAYS_REMAINING
    }

    public record Reading(Status status, int days) {
        public static Reading of(Status status) { return new Reading(status, 0); }
    }

    private static final String AVATAR_MOD_ID = "avatarmod";
    private static final long DAY_TICKS = 24_000L;
    private static final long FULL_MOON_END = 23_000L;
    private static final int MOON_PHASES = 8;

    private AvatarMoonCalendar() {
    }

    public static Reading read(Level level) {
        if (!ModList.get().isLoaded(AVATAR_MOD_ID)) {
            return Reading.of(Status.AVATAR_MISSING);
        }
        if (level == null) {
            return Reading.of(Status.WORLD_MISSING);
        }

        DimensionType dimension = level.dimensionType();
        // Exact dimension gates from AvatarMod 0.4.0.1 Bloodbending.fullMoon(Level):
        // hasSkyLight must be true and hasFixedTime must be false.
        if (!dimension.hasSkyLight() || dimension.hasFixedTime()) {
            return Reading.of(Status.LUNAR_CYCLE_UNAVAILABLE);
        }

        long timeOfDay = Math.floorMod(level.getDayTime(), DAY_TICKS);
        int phase = level.getMoonPhase(); // phase 0 is full moon; this is the same Level value AvatarMod reads.

        // AvatarMod's full-moon window is [13000, 23000) ticks of the day.
        // If phase 0 has not yet passed 23000, the full moon is tonight (or currently visible).
        if (phase == 0 && timeOfDay < FULL_MOON_END) {
            return Reading.of(Status.FULL_MOON_TONIGHT);
        }

        int days = Math.floorMod(MOON_PHASES - phase, MOON_PHASES);
        if (days == 0) {
            // Phase 0 has already passed its visibility window; the next phase-0 night is one full cycle away.
            days = MOON_PHASES;
        }
        return new Reading(Status.DAYS_REMAINING, days);
    }
}
