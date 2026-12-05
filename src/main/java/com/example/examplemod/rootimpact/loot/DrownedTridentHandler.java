package com.example.examplemod.rootimpact.loot;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Выпадение трезубца: единственный источник — утопленник, убитый игроком.
 * <p>
 * Шанс = {@link #BASE_CHANCE} + {@link #PER_LOOTING_LEVEL} за каждый уровень Добычи на оружии убийцы:
 * <pre>
 * без Добычи: 4%    Добыча I: 5%    Добыча II: 6%    Добыча III: 7%
 * </pre>
 * Для сравнения, в ванили трезубец выпадает как экипировка утопленника (~6% появления с трезубцем x 8,5%
 * шанс выпадения экипировки, то есть около 0,5% без Добычи), поэтому новый шанс заметно выше.
 * <p>
 * Чтобы вероятности не складывались, любой ванильный дроп трезубца у мобов удаляется, из таблиц лута трезубец
 * вырезается глобальным модификатором ({@link RestrictLootModifier}), а бросок выполняется ровно один раз
 * в этом обработчике. Урон трезубца не менялся.
 */
public class DrownedTridentHandler {

    public static final float BASE_CHANCE = 0.04F;
    public static final float PER_LOOTING_LEVEL = 0.01F;

    @SubscribeEvent
    public void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player) return;

        // Ванильный трезубец (экипировка) удаляем у любых мобов — единственный бросок делаем ниже
        event.getDrops().removeIf(drop -> drop.getItem().is(Items.TRIDENT));

        if (!(event.getEntity() instanceof Drowned drowned)) return;
        if (!(event.getSource().getEntity() instanceof Player)) return;
        if (!drowned.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;

        float chance = BASE_CHANCE + PER_LOOTING_LEVEL * lootingLevel(event.getSource());
        if (drowned.getRandom().nextFloat() < chance) {
            ItemEntity itemEntity = new ItemEntity(
                    drowned.level(), drowned.getX(), drowned.getY() + 0.5, drowned.getZ(),
                    new ItemStack(Items.TRIDENT));
            itemEntity.setDefaultPickUpDelay();
            event.getDrops().add(itemEntity);
        }
    }

    /** Уровень Добычи на оружии убийцы (0, если нет). */
    static int lootingLevel(DamageSource source) {
        ItemStack weapon = source.getWeaponItem();
        if (weapon == null && source.getEntity() instanceof LivingEntity killer) {
            weapon = killer.getMainHandItem();
        }
        if (weapon == null || weapon.isEmpty()) return 0;

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : weapon.getEnchantments().entrySet()) {
            if (entry.getKey().is(Enchantments.LOOTING)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }
}
