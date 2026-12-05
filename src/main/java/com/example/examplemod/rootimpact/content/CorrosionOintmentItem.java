package com.example.examplemod.rootimpact.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Коррозионная мазь. Единственное взаимодействие: ПКМ по ванильному Bedrock запускает таймер, по окончании
 * которого блок заменяется на Shattered Bedrock (см. {@link CorrosionState}). Всё решается на сервере;
 * клиент только показывает взмах руки, чтобы не запускать таймер дважды.
 * Предмет расходуется (1 шт.) только при успешном запуске.
 */
public class CorrosionOintmentItem extends Item {

    public CorrosionOintmentItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();

        if (!level.getBlockState(pos).is(Blocks.BEDROCK)) {
            return InteractionResult.PASS; // только ванильный Bedrock
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS; // клиент: только анимация, без логики
        }

        if (!CorrosionState.get(serverLevel).start(serverLevel, pos)) {
            return InteractionResult.PASS; // на этой позиции таймер уже идёт — повторно не запускаем, мазь не тратим
        }

        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.CONSUME;
    }
}
