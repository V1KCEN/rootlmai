package com.example.examplemod.rootimpact.sigil;

import com.example.examplemod.ExampleMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** Persistent server-wide map from each unique sigil to its monolith return pedestal. */
public final class SigilAnchorData extends SavedData {
    public static final String DATA_NAME = ExampleMod.MODID + "_sigil_anchors";

    public record Anchor(ResourceLocation dimension, BlockPos position) {}

    private final Map<ResourceLocation, Anchor> anchors = new HashMap<>();

    public static SigilAnchorData get(ServerLevel anyLevel) {
        return anyLevel.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SigilAnchorData::new, SigilAnchorData::load),
                DATA_NAME
        );
    }

    public Anchor getAnchor(ResourceLocation element) {
        return anchors.get(element);
    }

    public void setAnchor(ResourceLocation element, ResourceLocation dimension, BlockPos position) {
        anchors.put(element, new Anchor(dimension, position.immutable()));
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<ResourceLocation, Anchor> entry : anchors.entrySet()) {
            CompoundTag anchorTag = new CompoundTag();
            anchorTag.putString("element", entry.getKey().toString());
            anchorTag.putString("dimension", entry.getValue().dimension().toString());
            anchorTag.putLong("position", entry.getValue().position().asLong());
            list.add(anchorTag);
        }
        tag.put("anchors", list);
        return tag;
    }

    public static SigilAnchorData load(CompoundTag tag, HolderLookup.Provider provider) {
        SigilAnchorData data = new SigilAnchorData();
        ListTag list = tag.getList("anchors", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ResourceLocation element = ResourceLocation.tryParse(entry.getString("element"));
            ResourceLocation dimension = ResourceLocation.tryParse(entry.getString("dimension"));
            if (element == null || dimension == null || !entry.contains("position", Tag.TAG_LONG)) continue;
            data.anchors.put(element, new Anchor(dimension, BlockPos.of(entry.getLong("position"))));
        }
        return data;
    }
}
