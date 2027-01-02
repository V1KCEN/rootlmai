package com.example.examplemod.rootimpact.scars;

import com.example.examplemod.rootimpact.scars.ScarOpenPayload;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** OP-only command for opening the pixel scar editor. */
public final class ScarCommands {
    private ScarCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("scarri")
                .requires(source -> source.hasPermission(2))
                .executes(context -> open(context.getSource())));
    }

    private static int open(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PacketDistributor.sendToPlayer(player, new ScarOpenPayload());
        source.sendSuccess(() -> Component.literal("Открываю редактор шрамов."), false);
        return 1;
    }

    public static final class Events {
        @SubscribeEvent
        public void onRegisterCommands(RegisterCommandsEvent event) {
            register(event.getDispatcher());
        }
    }
}
