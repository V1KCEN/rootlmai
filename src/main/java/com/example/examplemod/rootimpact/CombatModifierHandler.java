package com.example.examplemod.rootimpact;

import com.example.examplemod.RootImpactConfig;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/**
 * Урон мечей и топоров на уровне характеристик предмета.
 * <p>
 * Итоговый урон оружия = (1.0 базовый урон игрока + ванильный модификатор предмета + бонус Sharpness) x множитель
 * (мечи {@code swordDamageMultiplier}, топоры {@code axeDamageMultiplier}). Результат записывается в
 * модификатор {@link Attributes#ATTACK_DAMAGE} предмета через {@link ItemAttributeModifierEvent},
 * поэтому tooltip показывает фактический урон, а в бою применяется именно он.
 * <p>
 * Sharpness в 1.21 — не атрибут, а эффект зачарования, который прибавляется к урону в момент удара.
 * Чтобы бонус не применялся дважды (в атрибуте и при ударе), миксин
 * {@code EnchantmentHelperDamageMixin} вычитает ванильный бонус Sharpness для мечей и топоров.
 * Условные зачарования (Smite, Bane of Arthropods и т.п.) зависят от цели удара и остаются ванильными.
 * ATTACK_SPEED и остальные атрибуты не затрагиваются.
 */
public class CombatModifierHandler {

    /** Базовый урон атаки игрока без оружия (константа vanilla ATTACK_DAMAGE base). */
    private static final double PLAYER_BASE_ATTACK_DAMAGE = 1.0D;

    /** id ванильного модификатора базового урона предмета. */
    private static final ResourceLocation BASE_ATTACK_DAMAGE_ID = Item.BASE_ATTACK_DAMAGE_ID;

    /** Подпадает ли предмет под изменение урона (меч или топор). */
    public static boolean appliesTo(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES));
    }

    /**
     * Ванильный бонус урона от Sharpness: 1.0 за первый уровень + 0.5 за каждый следующий.
     * Возвращает 0, если зачарования нет.
     */
    public static double sharpnessBonus(ItemStack stack) {
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : stack.getEnchantments().entrySet()) {
            if (entry.getKey().is(Enchantments.SHARPNESS)) {
                int level = entry.getIntValue();
                return level > 0 ? 1.0D + 0.5D * (level - 1) : 0.0D;
            }
        }
        return 0.0D;
    }

    @SubscribeEvent
    public void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (!appliesTo(stack)) return;

        double multiplier = stack.is(ItemTags.SWORDS)
                ? RootImpactConfig.SWORD_DAMAGE_MULTIPLIER.get()
                : RootImpactConfig.AXE_DAMAGE_MULTIPLIER.get();

        // Ищем ванильный модификатор ATTACK_DAMAGE предмета (id = base_attack_damage)
        Double vanillaItemModifier = null;
        for (ItemAttributeModifiers.Entry entry : event.getModifiers()) {
            if (entry.attribute().is(Attributes.ATTACK_DAMAGE)
                    && entry.modifier().id().equals(BASE_ATTACK_DAMAGE_ID)) {
                vanillaItemModifier = entry.modifier().amount();
                break;
            }
        }
        if (vanillaItemModifier == null) return;

        double totalVanilla = PLAYER_BASE_ATTACK_DAMAGE + vanillaItemModifier + sharpnessBonus(stack);
        double newModifier = totalVanilla * multiplier - PLAYER_BASE_ATTACK_DAMAGE;

        // Заменяем ванильный модификатор (тот же id — атомарная замена)
        event.replaceModifier(
                Attributes.ATTACK_DAMAGE,
                new AttributeModifier(BASE_ATTACK_DAMAGE_ID, newModifier, AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.MAINHAND
        );
    }
}
