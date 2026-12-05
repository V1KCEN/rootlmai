package com.example.examplemod.rootimpact.lives;

import com.example.examplemod.ExampleMod;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;
import java.util.UUID;

/** Регистрация пакета синхронизации Limited Lives и его отправка. */
@EventBusSubscriber(modid = ExampleMod.MODID)
public final class LivesNetworking {

    private LivesNetworking() {
    }

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                LivesSyncPayload.TYPE,
                LivesSyncPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientLivesData.update(payload))
        );
    }

    /** Отправляет игроку актуальное состояние жизней (только пока система включена). */
    public static void send(ServerPlayer player) {
        LivesState state = LivesState.get();
        UUID id = player.getUUID();
        boolean ghost = LivesState.isGhost(id);
        long remaining = ghost ? Math.max(0L, state.ghostUntil(id) - System.currentTimeMillis()) : 0L;
        // Список призраков нужен только самим призракам (остальные их не видят)
        List<UUID> ghosts = ghost ? List.copyOf(state.ghostIds()) : List.of();

        PacketDistributor.sendToPlayer(player,
                new LivesSyncPayload(state.getLives(id), state.maxLives(id), ghost, remaining, ghosts));
    }
}
