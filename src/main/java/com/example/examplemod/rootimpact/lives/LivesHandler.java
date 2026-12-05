package com.example.examplemod.rootimpact.lives;

import com.example.examplemod.RootImpactConfig;
import com.example.examplemod.rootimpact.vanish.VanishVisibility;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.UUID;

/** События Limited Lives: загрузка данных, смерть, таймер призрака, вход/возрождение, запрет подбора. */
public class LivesHandler {

    private static final int TIMER_CHECK_TICKS = 20;

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        LivesState.attach(event.getServer().overworld());
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        LivesCommands.register(event.getDispatcher());
    }

    /**
     * LOWEST: после TagRiHandler (NORMAL: износ deathwear и Deathdrop) и MineralDeathDropHandler (LOW: часть минералов),
     * чтобы Deathdrop и минералы выпали ровно один раз до изъятия вещей.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LivesService.onPlayerDeath(player);
        }
    }

    /** Раз в секунду: призраки, у которых вышел срок (реальное время), возвращаются в игру. */
    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % TIMER_CHECK_TICKS != 0) return;
        if (!LivesService.enabled()) return;

        // Раз в секунду отправляем клиентам состояние жизней (HUD и отрисовка призраков)
        for (ServerPlayer online : event.getServer().getPlayerList().getPlayers()) {
            LivesNetworking.send(online);
        }

        LivesState state = LivesState.get();
        long now = System.currentTimeMillis();
        for (UUID id : state.ghostIds()) {
            if (now < state.ghostUntil(id)) continue;
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                LivesService.restore(player);
            }
            // оффлайн-игрок будет возвращён при входе (время продолжает идти и при выключенном сервере)
        }
    }

    @SubscribeEvent
    public void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        LivesState state = LivesState.get();
        if (!LivesState.isGhost(player.getUUID())) return;

        // Срок мог истечь, пока игрока не было: возвращаем сразу, до любых действий игрока
        if (System.currentTimeMillis() >= state.ghostUntil(player.getUUID())) {
            LivesService.dedupeAgainstStash(player);
            LivesService.restore(player);
            return;
        }
        LivesService.dedupeAgainstStash(player);
        GhostAbilities.apply(player);
        VanishVisibility.refreshNearby(player);
        LivesService.refreshGhostVisibility(player.getServer());
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (!LivesService.enabled()) return;

        LivesState state = LivesState.get();
        if (LivesState.isGhost(player.getUUID())) {
            GhostAbilities.apply(player);
            VanishVisibility.refreshNearby(player);
            LivesService.refreshGhostVisibility(player.getServer());
            long left = state.ghostUntil(player.getUUID()) - System.currentTimeMillis();
            player.displayClientMessage(Component.literal(
                    "Вы стали призраком. Возвращение через " + LivesService.formatRemaining(left)), true);
        } else {
            player.displayClientMessage(Component.literal(
                    "Осталось жизней: " + state.getLives(player.getUUID()) + "/" + state.maxLives(player.getUUID())), true);
        }
    }

    /** Запрет подбора предметов призраком. */
    @SubscribeEvent
    public void onItemPickup(ItemEntityPickupEvent.Pre event) {
        if (!LivesService.enabled() || !RootImpactConfig.LIVES_GHOST_BLOCK_PICKUP.get()) return;
        if (LivesState.isGhost(event.getPlayer().getUUID())) {
            event.setCanPickup(TriState.FALSE);
        }
    }
}
