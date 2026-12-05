package com.example.examplemod.rootimpact.lives;

import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Set;

/**
 * Ограничения и особенности призрака: неуязвимость, отсутствие голода, запрет ломать/ставить блоки,
 * использовать предметы и атаковать, закрытый для призраков текстовый канал.
 * Открывать интерфейсы (сундуки, печи) можно, а манипуляции с предметами в них запрещены миксином
 * {@code AbstractContainerMenuGhostMixin}.
 */
public class GhostHandler {

    /** Команды, которыми призрак мог бы «достучаться» до живых игроков. */
    private static final Set<String> BLOCKED_COMMANDS = Set.of("say", "me", "msg", "tell", "w", "teammsg", "tm");

    private static boolean ghost(Player player) {
        return LivesService.enabled() && LivesState.isGhost(player.getUUID());
    }

    // ---------------- способности и голод ----------------

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !ghost(player)) return;
        if (player.tickCount % 10 == 0) {
            GhostAbilities.apply(player);     // восстанавливаем, если что-то сбросило (смена измерения и т.п.)
        }
        if (player.tickCount % 20 == 0) {
            player.getFoodData().setFoodLevel(20);   // голод полностью отключён
            player.getFoodData().setSaturation(20.0F);
        }
    }

    @SubscribeEvent
    public void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ghost(player)) {
            GhostAbilities.apply(player);
        }
    }

    // ---------------- неуязвимость ----------------

    @SubscribeEvent
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !ghost(player)) return;
        // Любой урон отменяется (падение, огонь, лава, мобы, void). Единственное исключение — команда /kill.
        if (event.getSource().is(DamageTypes.GENERIC_KILL)) return;
        event.setCanceled(true);
    }

    // ---------------- блоки, предметы, атаки ----------------

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (ghost(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player && ghost(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (ghost(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (ghost(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (ghost(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (ghost(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onUseItem(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && ghost(player)) event.setCanceled(true);
    }

    // ---------------- чат ----------------

    /**
     * Сообщения призраков видят только призраки (с пометкой черепа). Сообщения обычных игроков идут штатным
     * путём всем, включая призраков.
     */
    @SubscribeEvent
    public void onChat(ServerChatEvent event) {
        ServerPlayer speaker = event.getPlayer();
        if (!ghost(speaker)) return;

        event.setCanceled(true);
        MinecraftServer server = speaker.getServer();
        if (server == null) return;

        Component line = Component.literal("\u2620 ")
                .append(Component.literal("<").append(speaker.getDisplayName()).append("> "))
                .append(event.getMessage());
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            if (LivesState.isGhost(other.getUUID())) {
                other.sendSystemMessage(line);
            }
        }
    }

    /** Команды личных/общих сообщений призраку недоступны: через них он «достучался» бы до живых игроков. */
    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        ParseResults<CommandSourceStack> parse = event.getParseResults();
        if (!(parse.getContext().getSource().getEntity() instanceof ServerPlayer player) || !ghost(player)) return;

        String input = parse.getReader().getString().trim();
        if (input.startsWith("/")) input = input.substring(1);
        int space = input.indexOf(' ');
        String name = (space < 0 ? input : input.substring(0, space)).toLowerCase();
        if (BLOCKED_COMMANDS.contains(name)) {
            event.setCanceled(true);
            player.displayClientMessage(Component.literal("Призраки общаются только друг с другом в обычном чате."), true);
        }
    }
}
