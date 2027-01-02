package com.example.examplemod.rootimpact.scars;

import com.example.examplemod.ExampleMod;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Client-only handlers are isolated from dedicated-server class loading. */
@EventBusSubscriber(modid = ExampleMod.MODID, value = Dist.CLIENT)
public final class ScarClientNetworking {
    private ScarClientNetworking() {}

    public static void openEditor() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new ScarEditorScreen(minecraft.screen));
    }

    public static void receiveAtlas(ScarSyncPayload payload) {
        ScarClientData.update(payload.playerName(), payload.pixels());
        if (Minecraft.getInstance().screen instanceof ScarEditorScreen screen) {
            screen.receiveAtlas(payload.playerName(), payload.pixels());
        }
    }
}
