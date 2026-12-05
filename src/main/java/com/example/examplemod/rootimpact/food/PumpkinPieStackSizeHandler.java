package com.example.examplemod.rootimpact.food;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Тыквенный пирог: максимальный размер стака {@link #MAX_STACK} (задаётся как компонент по умолчанию
 * предмета в {@code ItemTweaks}). Этот обработчик только приводит к норме «старые» стаки, у которых
 * прежняя версия мода записала собственный компонент max_stack_size = 16: возвращает значение по умолчанию
 * и возвращает излишек в инвентарь отдельным стаком.
 */
public class PumpkinPieStackSizeHandler {

    public static final int MAX_STACK = 8;

    private static final int CHECK_INTERVAL_TICKS = 40;

    private final Map<UUID, Integer> tickCounters = new ConcurrentHashMap<>();

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;

        UUID uuid = player.getUUID();
        int counter = tickCounters.getOrDefault(uuid, 0) + 1;
        if (counter < CHECK_INTERVAL_TICKS) {
            tickCounters.put(uuid, counter);
            return;
        }
        tickCounters.put(uuid, 0);

        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            normalize(player, inv.items.get(i));
        }
        normalize(player, inv.offhand.get(0));
    }

    private static void normalize(Player player, ItemStack stack) {
        if (stack.isEmpty() || !stack.is(Items.PUMPKIN_PIE)) return;

        // set() со значением по умолчанию убирает "заплатку" компонента; remove() здесь нельзя —
        // он удалил бы компонент целиком (максимум стака стал бы 1).
        Integer current = stack.get(DataComponents.MAX_STACK_SIZE);
        if (current == null || current != MAX_STACK) {
            stack.set(DataComponents.MAX_STACK_SIZE, MAX_STACK);
        }

        int overflow = stack.getCount() - MAX_STACK;
        if (overflow > 0) {
            ItemStack extra = stack.split(overflow);
            player.getInventory().placeItemBackInInventory(extra);
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        tickCounters.remove(event.getEntity().getUUID());
    }
}
