package com.example.examplemod.rootimpact.content;

import com.example.examplemod.RootImpactConfig;
import com.example.examplemod.rootimpact.lives.LivesState;
import com.example.examplemod.rootimpact.vanish.VanishState;
import com.example.examplemod.rootimpact.vanish.VanishTracker;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Облака Порошка разоблачения. Облако — не сущность, а запись (измерение, центр, время окончания), поэтому нет постоянной
 * проверки мира: раз в 5 тиков обрабатываются только активные облака и только игроки внутри их радиуса.
 * <ul>
 *   <li><b>Обычная невидимость</b>: эффект Invisibility снимается полностью ({@code removeEffect}).</li>
 *   <li><b>Ваниш</b>: состояние Vanish не меняется; игрок получает Glowing, а на время свечения временно показывается
 *       всем наблюдателям ({@link VanishState#reveal}) — иначе скрытая сущность не была бы видна и со свечением.
 *       После окончания игрок снова скрывается; права, режим игры и таб не затрагиваются.</li>
 *   <li>Призраки Limited Lives — отдельное состояние и не затрагиваются.</li>
 * </ul>
 */
public class RevelationClouds {

    private static final int PROCESS_INTERVAL_TICKS = 5;

    private record Cloud(ResourceKey<Level> dimension, Vec3 center, long endTick) {
    }

    private static final List<Cloud> CLOUDS = new ArrayList<>();

    public static void spawn(ServerLevel level, Vec3 center) {
        long end = level.getGameTime() + RootImpactConfig.REVELATIONCLOUDSECONDS.get() * 20L;
        CLOUDS.add(new Cloud(level.dimension(), center, end));
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();

        // Возврат в Vanish тех, у кого временное раскрытие истекло (раз в секунду)
        if (tick % 20 == 0) {
            VanishState vanish = VanishState.get();
            for (java.util.UUID id : vanish.collectExpiredReveals()) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null) VanishTracker.updateForAll(player);
            }
        }

        if (CLOUDS.isEmpty() || tick % PROCESS_INTERVAL_TICKS != 0) return;

        double radius = RootImpactConfig.REVELATIONRADIUS.get();
        int glowTicks = RootImpactConfig.REVELATIONGLOWSECONDS.get() * 20;

        Iterator<Cloud> it = CLOUDS.iterator();
        while (it.hasNext()) {
            Cloud cloud = it.next();
            ServerLevel level = server.getLevel(cloud.dimension());
            if (level == null || level.getGameTime() >= cloud.endTick()) {
                it.remove();
                continue;
            }

            Vec3 c = cloud.center();
            level.sendParticles(ParticleTypes.WITCH, c.x, c.y + 0.5, c.z, 14, radius * 0.4, 0.5, radius * 0.4, 0.02);
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 0.5, c.z, 6, radius * 0.4, 0.5, radius * 0.4, 0.01);

            double radiusSq = radius * radius;
            AABB box = new AABB(c.x - radius, c.y - radius, c.z - radius, c.x + radius, c.y + radius, c.z + radius);
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, box,
                    p -> p.distanceToSqr(c) <= radiusSq)) {
                reveal(player, glowTicks);
            }
        }
    }

    private static void reveal(ServerPlayer player, int glowTicks) {
        if (LivesState.isGhost(player.getUUID())) return; // призрак — не ваниш администратора

        // Обычная невидимость: эффект снимается целиком
        if (player.hasEffect(MobEffects.INVISIBILITY)) {
            player.removeEffect(MobEffects.INVISIBILITY);
        }

        // Ваниш: не отключаем, а подсвечиваем и временно показываем
        VanishState vanish = VanishState.get();
        if (vanish.isAdminVanished(player.getUUID())) {
            player.addEffect(new MobEffectInstance(MobEffects.GLOWING, glowTicks, 0, false, false));
            boolean wasHidden = !vanish.isRevealed(player.getUUID());
            vanish.reveal(player.getUUID(), System.currentTimeMillis() + glowTicks * 50L);
            if (wasHidden) VanishTracker.updateForAll(player);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        VanishState.get().forgetReveal(event.getEntity().getUUID());
    }
}
