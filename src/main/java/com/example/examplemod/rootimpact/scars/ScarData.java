package com.example.examplemod.rootimpact.scars;

import com.example.examplemod.ExampleMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Persistent 64x64 transparent scar atlases, keyed by the actual in-game player name. */
public final class ScarData extends SavedData {
    public static final int WIDTH = 64;
    public static final int BYTES_PER_PIXEL = 4;
    public static final int PIXEL_BYTES = WIDTH * WIDTH * BYTES_PER_PIXEL;
    private static final String DATA_NAME = ExampleMod.MODID + "_player_scars";

    private final Map<String, byte[]> atlases = new HashMap<>();

    public static ScarData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ScarData::new, ScarData::load),
                DATA_NAME
        );
    }

    public static String normalizeName(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean validName(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{3,16}");
    }

    public byte[] getAtlas(String playerName) {
        byte[] value = atlases.get(normalizeName(playerName));
        return value == null ? new byte[PIXEL_BYTES] : Arrays.copyOf(value, value.length);
    }

    public void setAtlas(String playerName, byte[] pixels) {
        if (!validName(playerName) || pixels == null || pixels.length != PIXEL_BYTES) {
            throw new IllegalArgumentException("Invalid scar atlas or player name");
        }
        atlases.put(normalizeName(playerName), Arrays.copyOf(pixels, pixels.length));
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<String, byte[]> entry : atlases.entrySet()) {
            CompoundTag atlas = new CompoundTag();
            atlas.putString("name", entry.getKey());
            atlas.putByteArray("pixels", entry.getValue());
            list.add(atlas);
        }
        tag.put("atlases", list);
        return tag;
    }

    public static ScarData load(CompoundTag tag, HolderLookup.Provider provider) {
        ScarData data = new ScarData();
        ListTag list = tag.getList("atlases", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag atlas = list.getCompound(i);
            String name = atlas.getString("name");
            byte[] pixels = atlas.getByteArray("pixels");
            if (validName(name) && pixels.length == PIXEL_BYTES) {
                data.atlases.put(normalizeName(name), pixels);
            }
        }
        return data;
    }
}
