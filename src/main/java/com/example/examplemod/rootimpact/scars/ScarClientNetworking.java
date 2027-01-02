package com.example.examplemod.rootimpact.scars;

import com.example.examplemod.ExampleMod;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Client-only handlers are isolated from dedicated-server class loading. */
@EventBusSubscriber(modid = ExampleMod.MODID, value = Dist.CLIENT)
public final class ScarClientNetworking {
    private ScarClientNetworking() {}

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(ScarOpenPayload.TYPE, ScarOpenPayload.CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            Minecraft minecraft = Minecraft.getInstance();
                            minecraft.setScreen(new ScarEditorScreen(minecraft.screen));
                        }))
                .playToClient(ScarSyncPayload.TYPE, ScarSyncPayload.CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            ScarClientData.update(payload.playerName(), payload.pixels());
                            if (Minecraft.getInstance().screen instanceof ScarEditorScreen screen) {
                                screen.receiveAtlas(payload.playerName(), payload.pixels());
                            }
                        }));
    }
}
