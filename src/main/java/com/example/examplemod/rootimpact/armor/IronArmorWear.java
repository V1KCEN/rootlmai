package com.example.examplemod.rootimpact.armor;

import com.example.examplemod.RootImpactConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Бонус 3/4 железной брони: после потери заданной доли прочности (по умолчанию 50%) износ данной части брони
 * уменьшается на заданную долю (по умолчанию 25%). Бонус действует на ИЗНОС, а не на получаемый урон.
 * <p>
 * Дробный износ накапливается отдельно для каждой из четырёх частей брони каждого игрока: каждые
 * «сэкономленные» доли складываются, и при накоплении целой единицы она возвращается предмету.
 * Например, при 25% на четыре единицы износа приходится ровно одна возвращённая — без зависимости от округления
 * каждого удара.
 */
public final class IronArmorWear {

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    /** Накопленные доли возвращаемой прочности: игрок -> [голова, грудь, ноги, ступни]. */
    private static final Map<UUID, double[]> CARRY = new ConcurrentHashMap<>();

    private IronArmorWear() {
    }

    /**
     * @param stack        повреждённая часть брони
     * @param player       владелец
     * @param applied      сколько единиц прочности было реально потеряно этим вызовом
     * @param damageBefore повреждение предмета до этого вызова
     * @return сколько единиц прочности вернуть предмету (0..applied)
     */
    public static int refund(ItemStack stack, ServerPlayer player, int applied, int damageBefore) {
        if (applied <= 0) return 0;
        if (!ArmorSet.IRON.isPiece(stack.getItem()) || ArmorSet.IRON.tier(player) < 3) return 0;

        int slot = -1;
        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            if (player.getItemBySlot(ARMOR_SLOTS[i]) == stack) {
                slot = i;
                break;
            }
        }
        if (slot < 0) return 0;

        // Порог: часть брони уже потеряла не менее заданной доли максимальной прочности
        if (damageBefore < stack.getMaxDamage() * RootImpactConfig.IRON_WEAR_THRESHOLD.get()) return 0;

        double[] carry = CARRY.computeIfAbsent(player.getUUID(), id -> new double[ARMOR_SLOTS.length]);
        carry[slot] += applied * RootImpactConfig.IRON_WEAR_SAVING.get();
        int whole = (int) Math.floor(carry[slot]);
        carry[slot] -= whole;
        return Math.min(whole, applied);
    }

    public static void forget(UUID playerId) {
        CARRY.remove(playerId);
    }
}
