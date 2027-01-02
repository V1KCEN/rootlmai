package com.example.examplemod.rootimpact.scars;

import com.example.examplemod.ExampleMod;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Arrays;

/** Server-side permission checks, persistence and synchronization for the scar editor. */
@EventBusSubscriber(modid = ExampleMod.MODID)
public final class ScarNetworking {
    private ScarNetworking() {}

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(ScarRequestPayload.TYPE, ScarRequestPayload.CODEC,
                        (payload, context) -> context.enqueueWork(() -> requestAtlas(payload, (ServerPlayer) context.player())))
                .playToServer(ScarSavePayload.TYPE, ScarSavePayload.CODEC,
                        (payload, context) -> context.enqueueWork(() -> saveAtlas(payload, (ServerPlayer) context.player())))
                .playToClient(ScarOpenPayload.TYPE, ScarOpenPayload.CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (FMLEnvironment.dist == Dist.CLIENT) ScarClientNetworking.openEditor();
                        }))
                .playToClient(ScarSyncPayload.TYPE, ScarSyncPayload.CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (FMLEnvironment.dist == Dist.CLIENT) ScarClientNetworking.receiveAtlas(payload);
                        }));
    }

    private static boolean isOperator(ServerPlayer player) {
        return player.getServer().getPlayerList().isOp(player.getGameProfile());
    }

    private static void requestAtlas(ScarRequestPayload payload, ServerPlayer editor) {
        if (!isOperator(editor) || !ScarData.validName(payload.playerName())) return;

        ServerPlayer target = editor.getServer().getPlayerList().getPlayerByName(payload.playerName());
        String canonicalName = target == null ? payload.playerName() : target.getGameProfile().getName();
        byte[] pixels = ScarData.get(editor.serverLevel()).getAtlas(canonicalName);
        PacketDistributor.sendToPlayer(editor, new ScarSyncPayload(canonicalName, pixels));
    }

    private static void saveAtlas(ScarSavePayload payload, ServerPlayer editor) {
        if (!isOperator(editor)) return;
        if (!ScarData.validName(payload.playerName()) || payload.pixels().length != ScarData.PIXEL_BYTES) {
            editor.sendSystemMessage(net.minecraft.network.chat.Component.literal("Некорректные данные редактора шрамов."));
            return;
        }

        ServerPlayer target = editor.getServer().getPlayerList().getPlayerByName(payload.playerName());
        String canonicalName = target == null ? payload.playerName() : target.getGameProfile().getName();
        ScarData.get(editor.serverLevel()).setAtlas(canonicalName, payload.pixels());

        ScarSyncPayload update = new ScarSyncPayload(canonicalName, Arrays.copyOf(payload.pixels(), payload.pixels().length));
        for (ServerPlayer viewer : editor.getServer().getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(viewer, update);
        }
        editor.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Шрамы игрока " + canonicalName + " сохранены" +
                        (target == null ? ". Применятся при следующем входе." : " и синхронизированы.")
        ));
    }

    /** Sends connected players' saved overlays to newcomers and publishes the newcomer's overlay to everyone. */
    public static final class Events {
        @SubscribeEvent
        public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer joining)) return;
            ServerLevel level = joining.serverLevel();
            ScarData data = ScarData.get(level);

            for (ServerPlayer online : joining.getServer().getPlayerList().getPlayers()) {
                byte[] atlas = data.getAtlas(online.getGameProfile().getName());
                if (containsPaint(atlas)) {
                    PacketDistributor.sendToPlayer(joining, new ScarSyncPayload(online.getGameProfile().getName(), atlas));
                }
            }

            byte[] newPlayerAtlas = data.getAtlas(joining.getGameProfile().getName());
            if (containsPaint(newPlayerAtlas)) {
                ScarSyncPayload update = new ScarSyncPayload(joining.getGameProfile().getName(), newPlayerAtlas);
                for (ServerPlayer viewer : joining.getServer().getPlayerList().getPlayers()) {
                    if (viewer != joining) PacketDistributor.sendToPlayer(viewer, update);
                }
            }
        }
    }

    private static boolean containsPaint(byte[] atlas) {
        for (int i = 3; i < atlas.length; i += ScarData.BYTES_PER_PIXEL) {
            if ((atlas[i] & 0xFF) != 0) return true;
        }
        return false;
    }
}
