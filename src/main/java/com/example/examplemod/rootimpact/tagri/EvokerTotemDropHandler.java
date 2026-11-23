package com.example.examplemod.rootimpact.tagri;

import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.common.CommonHooks;

import java.util.Collection;
import java.util.Iterator;
import java.util.Random;

/**
 * Обработчик дропа тотема от эвокера.
 * <p>
 * Убирает гарантированный выпад тотема из ванильного лута эвокера.
 * Добавляет свой шанс выпадения: 3% базовый + 2% за уровень Looting (I = 5%, II = 7%, III = 9%).
 * Если тотем выпадает, он получает компонент {@link TotemUsesComponent} с 3 использованиями.
 */
public class EvokerTotemDropHandler {

    private static final Random RANDOM = new Random();

    /** Базовый шанс выпадения тотема (3%) */
    private static final float BASE_CHANCE = 0.03f;

    /** Дополнительный шанс за уровень Looting (2%) */
    private static final float LOOTING_BONUS = 0.02f;

    @SubscribeEvent
    public void onLivingDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();

        // Только для эвокеров
        if (!(entity instanceof Evoker)) return;

        DamageSource source = event.getSource();

        // Получаем уровень Looting от инструмента убийцы
        int lootingLevel = 0;
        if (source.getEntity() instanceof LivingEntity killer) {
            ItemStack tool = killer.getMainHandItem();
            lootingLevel = CommonHooks.getLootingLevel(tool, entity, source);
        }

        // Удаляем гарантированный тотем из ванильного дропа
        removeVanillaTotem(event.getDrops());

        // Рассчитываем шанс выпадения
        float chance = BASE_CHANCE + LOOTING_BONUS * lootingLevel;

        // Ролл на выпадение
        if (RANDOM.nextFloat() < chance) {
            // Создаем тотем с компонентом использований
            ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
            totem.set(TotemUsesComponent.TOTEM_USES.get(), new TotemUsesComponent(TotemUsesComponent.DEFAULT_USES));

            // Спавним тотем как ItemEntity
            ItemEntity itemEntity = new ItemEntity(
                    entity.level(),
                    entity.getX(),
                    entity.getY() + 0.5,
                    entity.getZ(),
                    totem
            );
            itemEntity.setDefaultPickUpDelay();
            event.getDrops().add(itemEntity);
        }
    }

    /**
     * Удаляет ванильный тотем бессмертия из списка дропа.
     * Ванильный лут эвокера гарантирует 1 тотем, мы его убираем.
     */
    private void removeVanillaTotem(Collection<ItemEntity> drops) {
        Iterator<ItemEntity> iterator = drops.iterator();
        while (iterator.hasNext()) {
            ItemEntity itemEntity = iterator.next();
            if (itemEntity.getItem().is(Items.TOTEM_OF_UNDYING)) {
                iterator.remove();
            }
        }
    }
}