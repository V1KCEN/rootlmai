package com.example.examplemod.rootimpact.lives;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;

/**
 * Способности призрака через штатные {@link Abilities} (как у Creative, но режим игры остаётся Survival):
 * <ul>
 *   <li>{@code mayfly} — полёт, как в Creative; столкновения с блоками сохраняются (это не Spectator);</li>
 *   <li>{@code invulnerable} — неуязвимость к урону; штатно же отключает голод и делает игрока не целью
 *       для мобов ({@code Player.canBeSeenAsEnemy}), в том числе для мобов из других модов.</li>
 * </ul>
 * Ломать/ставить блоки, брать предметы и атаковать призраку запрещают обработчики {@link GhostHandler}.
 */
public final class GhostAbilities {

    private GhostAbilities() {
    }

    public static void apply(ServerPlayer player) {
        Abilities abilities = player.getAbilities();
        if (!abilities.invulnerable || !abilities.mayfly) {
            abilities.invulnerable = true;
            abilities.mayfly = true;
            player.onUpdateAbilities();
        }
    }

    /** Возвращает обычные способности Survival (не трогает Creative/Spectator). */
    public static void clear(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;
        Abilities abilities = player.getAbilities();
        abilities.invulnerable = false;
        abilities.mayfly = false;
        abilities.flying = false;
        player.onUpdateAbilities();
    }
}
