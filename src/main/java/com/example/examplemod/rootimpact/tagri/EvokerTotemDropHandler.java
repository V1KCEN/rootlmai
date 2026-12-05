package com.example.examplemod.rootimpact.tagri;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Дроп тотема бессмертия с призывателя ({@code minecraft:evoker}, класс {@link Evoker} — тот же моб,
 * что обрабатывала прежняя версия этого обработчика; другие мобы не затрагиваются).
 * <p>
 * Шанс выпадения — ровно {@link #DROP_CHANCE} (5%), один бросок за убийство, Добыча (Looting) не влияет.
 * Ванильный тотем из лута удаляется (в ванили он падает всегда), поэтому вероятности не складываются.
 * Выпавший тотем имеет {@link TotemUsesComponent#DEFAULT_USES} использования.
 * Если в мире отключён {@code doMobLoot}, ничего не выпадает.
 */
public class EvokerTotemDropHandler {

    /** Вероятность выпадения тотема с призывателя. */
    public static final float DROP_CHANCE = 0.05F;

    @SubscribeEvent
    public void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Evoker evoker)) return;

        // Ванильный (гарантированный) тотем удаляем всегда: ровно один бросок — наш
        event.getDrops().removeIf(drop -> drop.getItem().is(Items.TOTEM_OF_UNDYING));

        if (!evoker.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        if (evoker.getRandom().nextFloat() >= DROP_CHANCE) return;

        ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
        totem.set(TotemUsesComponent.TOTEM_USES.get(), new TotemUsesComponent(TotemUsesComponent.DEFAULT_USES));

        ItemEntity itemEntity = new ItemEntity(
                evoker.level(), evoker.getX(), evoker.getY() + 0.5, evoker.getZ(), totem);
        itemEntity.setDefaultPickUpDelay();
        event.getDrops().add(itemEntity);
    }
}
