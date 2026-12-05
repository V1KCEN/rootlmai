package com.example.examplemod.rootimpact.lives;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Команды {@code /livesri}. {@code status} (о себе) доступна всем; всё остальное — OP 2 и выше.
 * Имена игроков подсказываются автодополнением {@link EntityArgument#player()}.
 */
public final class LivesCommands {

    private LivesCommands() {
    }

    private static boolean op(CommandSourceStack source) {
        return source.hasPermission(2);
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("livesri")
                .then(Commands.literal("status")
                        .executes(ctx -> status(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(LivesCommands::op)
                                .executes(ctx -> status(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("give").requires(LivesCommands::op)
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                        .executes(ctx -> change(ctx, +1)))))
                .then(Commands.literal("take").requires(LivesCommands::op)
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                        .executes(ctx -> change(ctx, -1)))))
                .then(Commands.literal("set").requires(LivesCommands::op)
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                        .executes(LivesCommands::set))))
                .then(Commands.literal("setmax").requires(LivesCommands::op)
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                .executes(LivesCommands::setMax)))
                .then(Commands.literal("resetmax").requires(LivesCommands::op)
                        .executes(LivesCommands::resetMax))
                .then(Commands.literal("reset").requires(LivesCommands::op)
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(LivesCommands::reset)))
                .then(Commands.literal("revive").requires(LivesCommands::op)
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(LivesCommands::revive)))
                .then(Commands.literal("ghosttime").requires(LivesCommands::op)
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(0))
                                        .executes(LivesCommands::ghostTime)))));
    }

    private static void reply(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSuccess(() -> Component.literal(text), true);
    }

    private static String describe(ServerPlayer player) {
        LivesState state = LivesState.get();
        UUID id = player.getUUID();
        StringBuilder sb = new StringBuilder(player.getGameProfile().getName())
                .append(": жизни ").append(state.getLives(id)).append('/').append(state.maxLives(id));
        if (LivesState.isGhost(id)) {
            long left = state.ghostUntil(id) - System.currentTimeMillis();
            sb.append(", призрак (осталось ").append(LivesService.formatRemaining(left)).append(')');
        } else {
            sb.append(", не призрак");
        }
        return sb.toString();
    }

    private static int status(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        reply(ctx, describe(target));
        return 1;
    }

    private static int change(CommandContext<CommandSourceStack> ctx, int sign) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        int amount = IntegerArgumentType.getInteger(ctx, "amount");
        LivesState state = LivesState.get();
        state.setLives(target.getUUID(), state.getLives(target.getUUID()) + sign * amount); // диапазон 1..максимум игрока (у живого игрока 0 быть не может)
        reply(ctx, describe(target));
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        // Значение выше максимума поднимает личный максимум игрока (10/10 при глобальном максимуме 7)
        LivesState.get().setLivesExtendingMax(target.getUUID(), IntegerArgumentType.getInteger(ctx, "amount"));
        reply(ctx, describe(target));
        return 1;
    }

    private static int setMax(CommandContext<CommandSourceStack> ctx) {
        LivesState.get().setMaxOverride(IntegerArgumentType.getInteger(ctx, "amount"));
        reply(ctx, "Глобальный максимум жизней: " + LivesState.get().maxLives());
        return 1;
    }

    private static int resetMax(CommandContext<CommandSourceStack> ctx) {
        LivesState.get().setMaxOverride(-1);
        reply(ctx, "Глобальный максимум жизней возвращён к конфигу: " + LivesState.get().maxLives());
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        if (LivesState.isGhost(target.getUUID())) {
            LivesService.restore(target); // сначала вернуть вещи
        }
        LivesState.get().resetPlayer(target.getUUID());
        reply(ctx, "Сброшено. " + describe(target));
        return 1;
    }

    private static int revive(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        if (!LivesState.isGhost(target.getUUID())) {
            ctx.getSource().sendFailure(Component.literal(target.getGameProfile().getName() + " не является призраком"));
            return 0;
        }
        LivesService.restore(target);
        reply(ctx, "Возвращён. " + describe(target));
        return 1;
    }

    private static int ghostTime(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        int seconds = IntegerArgumentType.getInteger(ctx, "seconds");
        if (!LivesState.isGhost(target.getUUID())) {
            ctx.getSource().sendFailure(Component.literal(target.getGameProfile().getName() + " не является призраком"));
            return 0;
        }
        LivesState.get().setGhostUntil(target.getUUID(), System.currentTimeMillis() + seconds * 1000L);
        if (seconds == 0) {
            LivesService.restore(target);
        }
        reply(ctx, describe(target));
        return 1;
    }
}
