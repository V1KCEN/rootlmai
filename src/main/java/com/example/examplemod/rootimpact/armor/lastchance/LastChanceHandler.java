package com.example.examplemod.rootimpact.armor.lastchance;

import com.example.examplemod.rootimpact.PlayerDataKeys;
import com.example.examplemod.rootimpact.lives.LivesState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Server-authoritative four-piece Last Chance survival bonus. */
public final class LastChanceHandler {
    private static final float SURVIVAL_FLOOR = 2.0F;
    private static final long COOLDOWN_MILLIS = 120_000L;
    private static final float ACTIVATION_CHANCE = 0.50F;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return;
        if (LivesState.isGhost(player.getUUID())) return;

        DamageSource source = event.getSource();
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        float damage = event.getNewDamage();
        if (damage <= 0.0F || !hasFullSet(player)) return;

        // NeoForge fires Pre before absorption is deducted. Mirror the project's existing guard
        // and calculate the health actually lost after absorption for the <= 2 HP threshold.
        float effectiveDamage = Math.max(0.0F, damage - player.getAbsorptionAmount());
        // Do not spend the set proc on a hit fully absorbed without any health loss.
        if (effectiveDamage <= 0.0F || player.getHealth() - effectiveDamage > SURVIVAL_FLOOR) return;

        long now = System.currentTimeMillis();
        long readyAt = player.getPersistentData().getLong(PlayerDataKeys.LAST_CHANCE_READY_AT);
        if (now < readyAt) return;

        // Exactly one server-side random roll for this qualifying damage event.
        if (player.getRandom().nextFloat() >= ACTIVATION_CHANCE) return;

        event.setNewDamage(0.0F);
        if (player.getHealth() < SURVIVAL_FLOOR) player.setHealth(SURVIVAL_FLOOR);
        player.clearFire();
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        player.getPersistentData().putLong(PlayerDataKeys.LAST_CHANCE_READY_AT, now + COOLDOWN_MILLIS);
    }

    private static boolean hasFullSet(ServerPlayer player) {
        return hasPiece(player.getItemBySlot(EquipmentSlot.HEAD), EquipmentSlot.HEAD, "helmet")
                && hasPiece(player.getItemBySlot(EquipmentSlot.CHEST), EquipmentSlot.CHEST, "chestplate")
                && hasPiece(player.getItemBySlot(EquipmentSlot.LEGS), EquipmentSlot.LEGS, "leggings")
                && hasPiece(player.getItemBySlot(EquipmentSlot.FEET), EquipmentSlot.FEET, "boots");
    }

    private static boolean hasPiece(ItemStack stack, EquipmentSlot slot, String expectedPiece) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ArmorItem armor)
                || armor.getEquipmentSlot() != slot) {
            return false;
        }
        LastChanceArmorMarker marker = stack.get(LastChanceContent.MARKER.get());
        return marker != null
                && LastChanceArmorMarker.SET_ID.equals(marker.setId())
                && expectedPiece.equals(marker.pieceId());
    }
}
