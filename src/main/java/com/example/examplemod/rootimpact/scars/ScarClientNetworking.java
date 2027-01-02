package com.example.examplemod.rootimpact.scars;

import net.minecraft.client.Minecraft;

/** Client-side callbacks invoked by ScarNetworking's registered payload handlers. */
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
