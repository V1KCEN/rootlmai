package com.example.examplemod.rootimpact.content;

import com.example.examplemod.rootimpact.forensics.InteractionLog;
import com.example.examplemod.rootimpact.forensics.InteractionLogHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Порошок-проявитель: ПКМ по блоку показывает историю взаимодействий с ним за последние минуты
 * (ник, время, действие, предметы и направление). Данные берутся из {@link InteractionLog}.
 */
public class FingerprintPowderItem extends Item {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    public FingerprintPowderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide || !(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        List<InteractionLog.Entry> entries = InteractionLog.INSTANCE.query(InteractionLogHandler.keyFor(level, pos));

        player.sendSystemMessage(Component.literal("Исследование блока: ").withStyle(ChatFormatting.GOLD)
                .append(state.getBlock().getName().copy().withStyle(ChatFormatting.YELLOW)));
        player.sendSystemMessage(Component.literal("Координаты: " + pos.getX() + " / " + pos.getY() + " / " + pos.getZ())
                .withStyle(ChatFormatting.GRAY));

        if (entries.isEmpty()) {
            player.sendSystemMessage(Component.literal("За последнее время взаимодействий не зафиксировано.")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return InteractionResult.CONSUME; // нечего показывать — порошок не тратится
        }
        for (InteractionLog.Entry entry : entries) {
            player.sendSystemMessage(describe(entry));
        }
        context.getItemInHand().consume(1, player);
        return InteractionResult.CONSUME;
    }

    private static Component describe(InteractionLog.Entry entry) {
        String time = TIME.format(Instant.ofEpochMilli(entry.time).atZone(ZoneId.systemDefault()));
        MutableComponent line = Component.literal(time + " — " + entry.name + " ").withStyle(ChatFormatting.WHITE);
        switch (entry.type) {
            case OPEN -> line.append("открыл(а) контейнер");
            case OPEN_UNCHANGED -> line.append("открыл(а) контейнер, содержимое не изменялось");
            case PUT -> line.append("положил(а) " + entry.count + " ").append(itemName(entry.id));
            case TAKE -> line.append("забрал(а) " + entry.count + " ").append(itemName(entry.id));
            case USE -> line.append("использовал(а) блок");
            case PLACE -> line.append("установил(а) ").append(blockName(entry.id));
            case BREAK -> line.append("разрушил(а) ").append(blockName(entry.id));
        }
        return line;
    }

    private static Component itemName(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)).getDescription();
    }

    private static Component blockName(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).getName();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.examplemod.fingerprint_powder").withStyle(ChatFormatting.GRAY));
    }
}
