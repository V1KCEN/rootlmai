package com.example.examplemod.rootimpact.content;

import com.example.examplemod.rootimpact.forensics.PlayerTrails;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Порошок следопыта: ПКМ проявляет частицами недавние следы других игроков вокруг (только пользователю). */
public class TrackerPowderItem extends Item {

    private static final int COOLDOWN_TICKS = 40;

    public TrackerPowderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        // Следы не найдены — порошок не тратится
        if (PlayerTrails.reveal(serverPlayer) > 0) {
            stack.consume(1, player);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.examplemod.tracker_powder").withStyle(ChatFormatting.GRAY));
    }
}
