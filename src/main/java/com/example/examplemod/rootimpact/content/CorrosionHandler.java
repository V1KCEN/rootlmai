package com.example.examplemod.rootimpact.content;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Раз в секунду проверяет таймеры Коррозионной мази в каждом серверном измерении. */
public class CorrosionHandler {

    private static final int CHECK_INTERVAL_TICKS = 20;

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.getGameTime() % CHECK_INTERVAL_TICKS != 0) return;

        CorrosionState state = CorrosionState.get(level);
        if (!state.isEmpty()) {
            state.process(level);
        }
    }
}
