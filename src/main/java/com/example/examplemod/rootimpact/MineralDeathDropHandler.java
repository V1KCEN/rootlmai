package com.example.examplemod.rootimpact;

import com.example.examplemod.ExampleMod;
import com.example.examplemod.RootImpactConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * При смерти игрока выпадает {@code mineralDeathDropPercent}% (по умолчанию 25%) его минералов.
 * <p>
 * Минералы определяются тегом предметов {@code examplemod:mineral_drops} (руды, слитки, самоцветы, сырьё, крупицы,
 * пыль из общих тегов {@code c:*}, плюс ванильные уголь, редстоун, лазурит и т.д.). Тег редактируется датапаком, поэтому
 * предметы других модов добавляются без правки кода.
 * <p>
 * Порядок на {@link LivingDeathEvent}: {@code TagRiHandler} (NORMAL: износ deathwear и выпадение Deathdrop) ->
 * этот обработчик (LOW) -> Limited Lives (LOWEST: изъятие остатка у призрака). Поэтому Deathdrop не затрагивается,
 * а оставшиеся 75% обрабатывает существующая система смерти (обычное выпадение либо временное изъятие у призрака).
 * Количество считается по ТИПУ предмета по всем слотам (41), округляется вниз; у стаков с разными компонентами
 * вычитание идёт с конца инвентаря. Повторное срабатывание на одну смерть исключено.
 */
public class MineralDeathDropHandler {

    public static final TagKey<Item> MINERALS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "mineral_drops"));

    /** Игровое время последней обработки смерти игрока: защита от двойного выпадения. */
    private final Map<UUID, Long> lastProcessed = new HashMap<>();

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        int percent = RootImpactConfig.MINERAL_DEATH_DROP_PERCENT.get();
        if (percent <= 0) return;

        long now = player.level().getGameTime();
        Long previous = this.lastProcessed.put(player.getUUID(), now);
        if (previous != null && previous == now) return; // эта смерть уже обработана

        Inventory inventory = player.getInventory();

        // Суммарное количество каждого типа минерала по всем слотам
        Map<Item, Integer> totals = new LinkedHashMap<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.is(MINERALS)) {
                totals.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        if (totals.isEmpty()) return;

        boolean changed = false;
        for (Map.Entry<Item, Integer> entry : totals.entrySet()) {
            int toDrop = (int) Math.floor(entry.getValue() * (percent / 100.0D)); // округление вниз
            if (toDrop <= 0) continue;
            changed |= removeAndDrop(player, inventory, entry.getKey(), toDrop);
        }
        if (changed) {
            player.inventoryMenu.broadcastChanges();
        }
    }

    /** Вынимает {@code amount} предметов типа {@code item} (с конца инвентаря) и выбрасывает их в мир. */
    private static boolean removeAndDrop(ServerPlayer player, Inventory inventory, Item item, int amount) {
        int remaining = amount;
        boolean dropped = false;
        for (int slot = inventory.getContainerSize() - 1; slot >= 0 && remaining > 0; slot--) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || stack.getItem() != item) continue;

            int take = Math.min(remaining, stack.getCount());
            ItemStack part = stack.copyWithCount(take);   // компоненты сохраняются
            stack.shrink(take);
            if (stack.isEmpty()) inventory.setItem(slot, ItemStack.EMPTY);

            player.drop(part, false);                     // как у Deathdrop: в мир, без броска от руки
            remaining -= take;
            dropped = true;
        }
        return dropped;
    }

    @SubscribeEvent
    public void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        this.lastProcessed.remove(event.getEntity().getUUID());
    }
}
