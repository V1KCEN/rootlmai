package com.example.examplemod.rootimpact.sigil;

import com.example.examplemod.rootimpact.compat.avatar.GnosisContent;
import com.example.examplemod.rootimpact.content.ModContent;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** OP-only commands for configuring the five sigil return pedestals. */
public final class SigilCommands {
    private SigilCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("sigilri")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("set")
                        .then(Commands.argument("element", ResourceLocationArgument.id())
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(SigilCommands::set))))
                .then(Commands.literal("info")
                        .then(Commands.argument("element", ResourceLocationArgument.id())
                                .executes(SigilCommands::info))));
    }

    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var source = context.getSource();
        ServerLevel level = source.getLevel();
        var element = ResourceLocationArgument.getId(context, "element");
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(context, "pos");

        if (!GnosisContent.isSupportedSigilElement(element)) {
            source.sendFailure(Component.literal("Неизвестный сигил. Допустимые значения: avatarmod:air, avatarmod:fire, avatarmod:earth, avatarmod:water, avatarmod:energybending."));
            return 0;
        }
        if (!Level.isInSpawnableBounds(pos)) {
            source.sendFailure(Component.literal("Координаты пьедестала находятся за пределами допустимой области мира."));
            return 0;
        }

        var current = level.getBlockState(pos);
        if (!current.isAir() && !current.is(ModContent.SIGIL_PEDESTAL.get())) {
            source.sendFailure(Component.literal("В указанной точке уже находится другой блок. Освободи координату."));
            return 0;
        }

        level.setBlockAndUpdate(pos, ModContent.SIGIL_PEDESTAL.get().defaultBlockState());

        SigilAnchorData data = SigilAnchorData.get(level);
        SigilAnchorData.Anchor previous = data.getAnchor(element);
        data.setAnchor(element, level.dimension().location(), pos);

        if (previous == null) {
            ItemStack stack = GnosisContent.createSigil(element);
            ItemEntity display = new ItemEntity(level,
                    pos.getX() + 0.5, pos.getY() + 1.18, pos.getZ() + 0.5, stack);
            display.setDefaultPickUpDelay();
            display.setNeverDespawn();
            if (!level.addFreshEntity(display)) {
                display.discard();
                source.sendFailure(Component.literal("Не удалось создать сигил на пьедестале."));
                return 0;
            }
        } else if (!previous.position().equals(pos) || !previous.dimension().equals(level.dimension().location())) {
            ResourceKey<Level> oldDimension = ResourceKey.create(Registries.DIMENSION, previous.dimension());
            ServerLevel oldLevel = source.getServer().getLevel(oldDimension);
            if (oldLevel != null && oldLevel.hasChunkAt(previous.position())
                    && oldLevel.getBlockState(previous.position()).is(ModContent.SIGIL_PEDESTAL.get())) {
                oldLevel.setBlockAndUpdate(previous.position(), Blocks.AIR.defaultBlockState());
            }
        }

        String suffix = previous == null ? " Создан новый сигил." : " Точка возврата обновлена; дубликат не создавался.";
        source.sendSuccess(() -> Component.literal("Пьедестал сигила " + element + " установлен: "
                + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " (" + level.dimension().location() + ")." + suffix), true);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        var source = context.getSource();
        var element = ResourceLocationArgument.getId(context, "element");
        if (!GnosisContent.isSupportedSigilElement(element)) {
            source.sendFailure(Component.literal("Неизвестный сигил: " + element));
            return 0;
        }
        SigilAnchorData.Anchor anchor = SigilAnchorData.get(source.getLevel()).getAnchor(element);
        if (anchor == null) {
            source.sendFailure(Component.literal("Для сигила " + element + " точка возврата ещё не настроена."));
            return 0;
        }
        BlockPos pos = anchor.position();
        source.sendSuccess(() -> Component.literal("Сигил " + element + " возвращается в "
                + anchor.dimension() + " @ " + pos.getX() + " " + pos.getY() + " " + pos.getZ()), false);
        return 1;
    }

    public static final class Events {
        @SubscribeEvent
        public void onRegisterCommands(RegisterCommandsEvent event) {
            register(event.getDispatcher());
        }
    }
}
