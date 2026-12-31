package com.example.examplemod.rootimpact;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Ключи данных игрока, хранимые в {@code getPersistentData()} (сохраняются вместе с игроком и
 * переживают перезаход и перезапуск сервера). При смерти/возрождении создаётся новый объект игрока,
 * поэтому значения копируются со старого объекта на новый в {@link #onPlayerClone}.
 */
public class PlayerDataKeys {

    /** Игровое время (тики), когда снова готова способность алмазного комплекта. */
    public static final String DIAMOND_READY_AT = "examplemod_diamond_ready_at";

    /** Абсолютное время Unix в миллисекундах, когда снова готов бонус Last Chance. */
    public static final String LAST_CHANCE_READY_AT = "examplemod_last_chance_ready_at";

    /** Исходный режим игры (id) до перевода в ограниченный креатив тегом; ключ есть только пока режим активен. */
    public static final String TAG_CREATIVE_PREVIOUS_MODE = "examplemod_tag_creative_prev_mode";

    private static final String[] KEYS = {DIAMOND_READY_AT, LAST_CHANCE_READY_AT, TAG_CREATIVE_PREVIOUS_MODE};

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        var from = event.getOriginal().getPersistentData();
        var to = event.getEntity().getPersistentData();
        for (String key : KEYS) {
            if (from.contains(key)) {
                to.put(key, from.get(key).copy());
            }
        }
    }
}
