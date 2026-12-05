package com.example.examplemod.rootimpact.content;

import com.example.examplemod.ExampleMod;
import com.example.examplemod.RootImpactConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Таймеры Коррозионной мази для одного измерения (отдельное хранилище на каждое измерение,
 * поэтому позиция однозначно привязана к измерению). Хранится позиция и игровое время окончания
 * ({@link ServerLevel#getGameTime()}); данные переживают перезапуск сервера.
 * <p>
 * Чанки ради таймера не загружаются: просроченная запись обрабатывается, когда чанк загружен.
 * Если на позиции уже не Bedrock, запись просто отменяется.
 */
public class CorrosionState extends SavedData {

    public static final String DATA_NAME = ExampleMod.MODID + "_corrosion";

    /** позиция блока (BlockPos.asLong) -> игровое время окончания */
    private final Map<Long, Long> pending = new HashMap<>();

    public static CorrosionState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CorrosionState::new, CorrosionState::load), DATA_NAME);
    }

    /** Запускает таймер; false, если на этой позиции он уже идёт. */
    public boolean start(ServerLevel level, BlockPos pos) {
        long key = pos.asLong();
        if (this.pending.containsKey(key)) return false;
        long delay = RootImpactConfig.CORROSION_OINTMENT_DELAY_TICKS.get();
        this.pending.put(key, level.getGameTime() + delay);
        setDirty();
        return true;
    }

    public boolean isEmpty() {
        return this.pending.isEmpty();
    }

    /**
     * Обрабатывает истёкшие таймеры. Незагруженные чанки пропускаются (запись остаётся до загрузки).
     */
    public void process(ServerLevel level) {
        long now = level.getGameTime();
        boolean changed = false;

        Iterator<Map.Entry<Long, Long>> it = this.pending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, Long> entry = it.next();
            if (now < entry.getValue()) continue;

            BlockPos pos = BlockPos.of(entry.getKey());
            if (!level.isLoaded(pos)) continue; // не загружаем чанк ради таймера

            if (level.getBlockState(pos).is(Blocks.BEDROCK)) {
                level.setBlock(pos, ModContent.SHATTERED_BEDROCK.get().defaultBlockState(), 3);
            }
            // Если блок уже не Bedrock — преобразование отменяется, чужой блок не трогаем
            it.remove();
            changed = true;
        }
        if (changed) setDirty();
    }

    public static CorrosionState load(CompoundTag tag, HolderLookup.Provider provider) {
        CorrosionState state = new CorrosionState();
        ListTag list = tag.getList("pending", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            state.pending.put(entry.getLong("pos"), entry.getLong("end"));
        }
        return state;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<Long, Long> entry : this.pending.entrySet()) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putLong("pos", entry.getKey());
            entryTag.putLong("end", entry.getValue());
            list.add(entryTag);
        }
        tag.put("pending", list);
        return tag;
    }
}
