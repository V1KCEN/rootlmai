package com.example.examplemod.rootimpact.content;

import com.example.examplemod.rootimpact.compat.avatar.AvatarMoonCalendar;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Displays a live, world-time-based forecast of AvatarMod's full-moon night. */
public final class FullMoonCalendarItem extends Item {
    public FullMoonCalendarItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.examplemod.full_moon_calendar.description")
                .withStyle(ChatFormatting.GRAY));

        AvatarMoonCalendar.Reading reading = AvatarMoonCalendar.read(context.level());
        switch (reading.status()) {
            case AVATAR_MISSING -> tooltip.add(Component.translatable("tooltip.examplemod.full_moon_calendar.requires_avatar")
                    .withStyle(ChatFormatting.RED));
            case WORLD_MISSING -> tooltip.add(Component.translatable("tooltip.examplemod.full_moon_calendar.no_world")
                    .withStyle(ChatFormatting.GRAY));
            case LUNAR_CYCLE_UNAVAILABLE -> tooltip.add(Component.translatable("tooltip.examplemod.full_moon_calendar.no_lunar_cycle")
                    .withStyle(ChatFormatting.GRAY));
            case FULL_MOON_TONIGHT -> tooltip.add(Component.translatable("tooltip.examplemod.full_moon_calendar.full_moon_tonight")
                    .withStyle(ChatFormatting.AQUA));
            case DAYS_REMAINING -> {
                int days = reading.days();
                String key = days == 1 ? "one" : russianFew(days) ? "few" : "many";
                tooltip.add(Component.translatable("tooltip.examplemod.full_moon_calendar.days." + key, days)
                        .withStyle(ChatFormatting.AQUA));
            }
        }
    }

    private static boolean russianFew(int value) {
        int lastTwo = value % 100;
        int last = value % 10;
        return lastTwo < 11 || lastTwo > 14 ? last >= 2 && last <= 4 : false;
    }
}
