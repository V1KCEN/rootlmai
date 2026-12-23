package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Постоянная история приобретённых элементов и подэлементов по UUID игрока (SavedData мира) и список элементов,
 * которые сейчас удерживаются ТОЛЬКО Гнозисом.
 * <p>
 * Хранятся стабильные идентификаторы ({@code namespace:path}), а не названия и не номера. Обычное удаление доступа
 * историю НЕ стирает; стирает её только команда администратора ({@link #clear}). История сама по себе доступа не даёт.
 * Сама прогрессия (опыт, уровни, техники) здесь не дублируется — она остаётся в {@code BendingData.progress} Avatar.
 */
public class AvatarHistory extends SavedData {

    public static final String DATA_NAME = ExampleMod.MODID + "_avatar_history";

    private static AvatarHistory instance = new AvatarHistory();

    private final Map<UUID, Set<ResourceLocation>> acquired = new HashMap<>();
    private final Map<UUID, Set<ResourceLocation>> gnosisOnly = new HashMap<>();

    public static AvatarHistory get() {
        return instance;
    }

    public static void attach(ServerLevel overworld) {
        instance = overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(AvatarHistory::new, AvatarHistory::load), DATA_NAME);
    }

    public void record(UUID player, ResourceLocation element) {
        if (this.acquired.computeIfAbsent(player, k -> new LinkedHashSet<>()).add(element)) {
            setDirty();
        }
    }

    public Set<ResourceLocation> acquired(UUID player) {
        return new LinkedHashSet<>(this.acquired.getOrDefault(player, Set.of()));
    }

    public boolean isGnosisOnly(UUID player, ResourceLocation element) {
        return this.gnosisOnly.getOrDefault(player, Set.of()).contains(element);
    }

    public Set<ResourceLocation> gnosisOnly(UUID player) {
        return new HashSet<>(this.gnosisOnly.getOrDefault(player, Set.of()));
    }

    public void markGnosisOnly(UUID player, ResourceLocation element) {
        if (this.gnosisOnly.computeIfAbsent(player, k -> new HashSet<>()).add(element)) setDirty();
    }

    public void unmarkGnosisOnly(UUID player, ResourceLocation element) {
        Set<ResourceLocation> set = this.gnosisOnly.get(player);
        if (set != null && set.remove(element)) {
            if (set.isEmpty()) this.gnosisOnly.remove(player);
            setDirty();
        }
    }

    /** Полная очистка истории ОДНОГО игрока (команда администратора). Другие игроки не затрагиваются. */
    public void clear(UUID player) {
        // Пометки Гнозиса сохраняются: иначе удерживаемый им доступ после сброса стал бы постоянным
        if (this.acquired.remove(player) != null) setDirty();
    }

    // ------------------------------------------------------------------

    private static void write(CompoundTag root, String key, Map<UUID, Set<ResourceLocation>> source) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Set<ResourceLocation>> entry : source.entrySet()) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("uuid", entry.getKey());
            ListTag ids = new ListTag();
            for (ResourceLocation id : entry.getValue()) ids.add(StringTag.valueOf(id.toString()));
            tag.put("ids", ids);
            list.add(tag);
        }
        root.put(key, list);
    }

    private static void read(CompoundTag root, String key, Map<UUID, Set<ResourceLocation>> target) {
        ListTag list = root.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            if (!tag.hasUUID("uuid")) continue;
            Set<ResourceLocation> ids = new LinkedHashSet<>();
            ListTag idList = tag.getList("ids", Tag.TAG_STRING);
            for (int j = 0; j < idList.size(); j++) {
                ResourceLocation id = ResourceLocation.tryParse(idList.getString(j)); // повреждённые записи пропускаются
                if (id != null) ids.add(id);
            }
            target.put(tag.getUUID("uuid"), ids);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        write(tag, "acquired", this.acquired);
        write(tag, "gnosis_only", this.gnosisOnly);
        return tag;
    }

    public static AvatarHistory load(CompoundTag tag, HolderLookup.Provider provider) {
        AvatarHistory history = new AvatarHistory();
        read(tag, "acquired", history.acquired);
        read(tag, "gnosis_only", history.gnosisOnly);
        return history;
    }
}
