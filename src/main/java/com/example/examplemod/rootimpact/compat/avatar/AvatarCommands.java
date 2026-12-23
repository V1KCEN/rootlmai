package com.example.examplemod.rootimpact.compat.avatar;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Команды совместимости с Avatar (OP 2 и выше, как остальные административные команды ROOT IMPACT; обычным игрокам
 * не предлагаются):
 * <ul>
 *   <li>{@code /avatarri reset <игрок>} — ЕДИНСТВЕННАЯ обычная операция полного сброса: очищает прогрессию Avatar и историю
 *       приобретённых элементов одного игрока;</li>
 *   <li>{@code /avatarri gnosis <игрок> <элемент>} — выдаёт Гнозис с указанным элементом (способов добычи у предмета нет).</li>
 * </ul>
 */
public final class AvatarCommands {

    private AvatarCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("avatarri")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("reset")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(AvatarCommands::reset)))
                .then(Commands.literal("gnosis")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("element", ResourceLocationArgument.id())
                                        .executes(AvatarCommands::gnosis)))));
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        AvatarBridge bridge = AvatarCompat.bridge();
        if (bridge == null) {
            ctx.getSource().sendFailure(Component.literal("Avatar: Bending Arts недоступен — сбрасывать нечего."));
            return 0;
        }
        try {
            AvatarGuards.runWithWipeAllowed(() -> {
                try {
                    bridge.wipeProgress(bridge.data(target)); // только этот игрок
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
            AvatarHistory.get().clear(target.getUUID());
            bridge.markDirty(target);
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("сброс прогрессии", e);
            ctx.getSource().sendFailure(Component.literal("Не удалось выполнить сброс (см. лог сервера)."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Прогрессия и история элементов игрока "
                + target.getGameProfile().getName() + " полностью сброшены."), true);
        return 1;
    }

    private static int gnosis(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "element");
        AvatarBridge bridge = AvatarCompat.bridge();
        try {
            if (bridge == null || !AvatarAccessManager.GNOSIS_ELEMENTS.contains(id) || bridge.elementById(id) == null) {
                ctx.getSource().sendFailure(Component.literal("Неизвестный элемент Avatar: " + id));
                return 0;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            AvatarCompat.fail("проверка элемента", e);
            return 0;
        }
        target.getInventory().placeItemBackInInventory(GnosisContent.create(id));
        ctx.getSource().sendSuccess(() -> Component.literal("Выдан Гнозис: " + id), true);
        return 1;
    }
}
