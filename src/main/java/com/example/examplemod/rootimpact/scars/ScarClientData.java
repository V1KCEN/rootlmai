package com.example.examplemod.rootimpact.scars;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Client cache and dynamic transparent textures for online player scar overlays. */
public final class ScarClientData {
    private static final Map<String, byte[]> ATLASES = new HashMap<>();
    private static final Map<String, DynamicTexture> TEXTURES = new HashMap<>();
    private static final Map<String, ResourceLocation> TEXTURE_IDS = new HashMap<>();

    private ScarClientData() {}

    private static String key(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean hasScars(String name) {
        byte[] pixels = ATLASES.get(key(name));
        if (pixels == null) return false;
        for (int i = 3; i < pixels.length; i += ScarData.BYTES_PER_PIXEL) {
            if ((pixels[i] & 0xFF) != 0) return true;
        }
        return false;
    }

    public static ResourceLocation textureFor(String name) {
        return TEXTURE_IDS.get(key(name));
    }

    public static byte[] pixelsFor(String name) {
        byte[] pixels = ATLASES.get(key(name));
        return pixels == null ? new byte[ScarData.PIXEL_BYTES] : Arrays.copyOf(pixels, pixels.length);
    }

    /** Updates the local atlas immediately, so the 3D preview reflects each brush stroke before saving. */
    public static void update(String playerName, byte[] rgba) {
        if (rgba == null || rgba.length != ScarData.PIXEL_BYTES) return;
        String key = key(playerName);
        if (key.isEmpty()) return;
        byte[] copy = Arrays.copyOf(rgba, rgba.length);
        ATLASES.put(key, copy);

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) return;

        DynamicTexture texture = TEXTURES.get(key);
        if (texture == null) {
            texture = new DynamicTexture(new NativeImage(ScarData.WIDTH, ScarData.WIDTH, true));
            ResourceLocation id = minecraft.getTextureManager().register("scar_overlay_" + Integer.toHexString(key.hashCode()), texture);
            TEXTURES.put(key, texture);
            TEXTURE_IDS.put(key, id);
        }

        NativeImage image = texture.getPixels();
        for (int y = 0; y < ScarData.WIDTH; y++) {
            for (int x = 0; x < ScarData.WIDTH; x++) {
                int offset = (y * ScarData.WIDTH + x) * ScarData.BYTES_PER_PIXEL;
                int red = copy[offset] & 0xFF;
                int green = copy[offset + 1] & 0xFF;
                int blue = copy[offset + 2] & 0xFF;
                int alpha = copy[offset + 3] & 0xFF;
                // NativeImage's packed RGBA pixel is ABGR in the integer representation.
                int abgr = alpha << 24 | blue << 16 | green << 8 | red;
                image.setPixelRGBA(x, y, abgr);
            }
        }
        texture.upload();
    }
}
