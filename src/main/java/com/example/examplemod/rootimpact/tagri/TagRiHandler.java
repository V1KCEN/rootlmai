package com.example.examplemod.rootimpact.tagri;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Event handler for the ROOT IMPACT item tag system ({@code /tagri}).
 *
 * <ul>
 *   <li>Consumes one gentle charge when the owner takes damage ({@link LivingDamageEvent.Post})</li>
 *   <li>Drops items tagged {@code deathdrop} on owner death ({@link LivingDeathEvent})</li>
 *   <li>Adds lore lines to item tooltips ({@link ItemTooltipEvent})</li>
 *   <li>Controls stack merging for tagged items ({@link ItemStackedOnOtherEvent})</li>
 *   <li>Registers the {@code /tagri} command ({@link RegisterCommandsEvent})</li>
 * </ul>
 */
public class TagRiHandler {

    @SubscribeEvent
    public void onLivingDamagePost(LivingDamageEvent.Post event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof ServerPlayer player)) return;

        float damage = event.getNewDamage();
        if (damage <= 0.0F) return; // damage was not actually applied

        boolean changed = false;
        List<ItemStack> items = player.getInventory().items;

        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) continue;

            TagRiComponent component = stack.get(TagRiComponent.TAG_RI.get());
            if (component == null || !component.hasGentleTag()) continue;

            int newUses = component.gentleUses() - 1;

            if (newUses <= 0) {
                playBreakSound(player);
                stack.setCount(0);
                changed = true;
            } else {
                TagRiComponent updated = new TagRiComponent(new ArrayList<>(component.tags()), newUses, component.gentleMax());
                stack.set(TagRiComponent.TAG_RI.get(), updated);
                changed = true;
            }
        }

        if (changed) {
            player.inventoryMenu.broadcastChanges();
        }
    }

    private static void playBreakSound(ServerPlayer player) {
        player.level().playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_BREAK,
                SoundSource.PLAYERS,
                1.0F,
                1.0F
        );
    }

    /**
     * Drops items tagged {@code deathdrop} from the player's inventory onto the ground
     * and clears their slots so vanilla {@code dropAllLoot()} does not duplicate them.
     * Separated into its own method so the future player-to-ghost system can reuse it.
     *
     * @param player the player who dies (or transforms into a ghost)
     * @return true if at least one deathdrop item was dropped
     */
    public static boolean dropDeathdropItems(ServerPlayer player) {
        var inventory = player.getInventory();
        boolean dropped = false;

        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;

            TagRiComponent component = stack.get(TagRiComponent.TAG_RI.get());
            if (component == null || !component.hasTag(TagRiTags.DEATHDROP)) continue;

            ItemStack dropCopy = stack.copy();
            player.drop(dropCopy, false);

            inventory.setItem(i, ItemStack.EMPTY);
            dropped = true;
        }

        if (dropped) {
            player.inventoryMenu.broadcastChanges();
        }
        return dropped;
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof ServerPlayer player)) return;

        dropDeathdropItems(player);
    }

    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        TagRiComponent component = stack.get(TagRiComponent.TAG_RI.get());
        if (component == null || component.tags().isEmpty()) return;

        List<Component> tooltip = event.getToolTip();
        Set<String> tags = component.tags();

        if (tags.contains(TagRiTags.DEATHDROP)) {
            tooltip.add(TagRiTags.LORE_DEATHDROP);
        }
        if (tags.contains(TagRiTags.GENTLE_5)) {
            tooltip.add(TagRiTags.LORE_GENTLE_5);
        }
        if (tags.contains(TagRiTags.GENTLE_3)) {
            tooltip.add(TagRiTags.LORE_GENTLE_3);
        }
        if (tags.contains(TagRiTags.GENTLE_1)) {
            tooltip.add(TagRiTags.LORE_GENTLE_1);
        }
    }

    @SubscribeEvent
    public void onItemStackedOnOther(ItemStackedOnOtherEvent event) {
        ItemStack carried = event.getCarriedItem();
        ItemStack stacked = event.getStackedOnItem();

        TagRiComponent carriedComp = carried.get(TagRiComponent.TAG_RI.get());
        TagRiComponent stackedComp = stacked.get(TagRiComponent.TAG_RI.get());

        if (carriedComp == null && stackedComp == null) return;

        if (carriedComp != null && stackedComp != null) {
            String carriedGentle = carriedComp.tags().stream()
                    .filter(TagRiTags.GENTLE_TAGS::contains)
                    .findFirst().orElse(null);
            String stackedGentle = stackedComp.tags().stream()
                    .filter(TagRiTags.GENTLE_TAGS::contains)
                    .findFirst().orElse(null);

            if (carriedGentle != null && stackedGentle != null
                    && !Objects.equals(carriedGentle, stackedGentle)) {
                // different gentle tags - deny merging the stacks (cancel = deny)
                event.setCanceled(true);
                return;
            }

            Set<String> mergedTags = new HashSet<>(carriedComp.tags());
            mergedTags.addAll(stackedComp.tags());

            // keep at most one gentle tag after the merge
            List<String> gentleInMerged = mergedTags.stream()
                    .filter(TagRiTags.GENTLE_TAGS::contains)
                    .collect(Collectors.toList());
            if (gentleInMerged.size() > 1) {
                mergedTags.removeAll(gentleInMerged.subList(1, gentleInMerged.size()));
            }

            int maxUses = Math.max(carriedComp.gentleMax(), stackedComp.gentleMax());
            TagRiComponent merged = new TagRiComponent(new ArrayList<>(mergedTags), maxUses, maxUses);
            stacked.set(TagRiComponent.TAG_RI.get(), merged);
            carried.set(TagRiComponent.TAG_RI.get(), merged);
        } else if (carriedComp != null) {
            stacked.set(TagRiComponent.TAG_RI.get(), carriedComp);
        } else {
            carried.set(TagRiComponent.TAG_RI.get(), stackedComp);
        }
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        TagRiCommands.register(event.getDispatcher());
    }
}

