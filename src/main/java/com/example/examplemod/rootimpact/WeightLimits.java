package com.example.examplemod.rootimpact;

import com.example.examplemod.RootImpactConfig;
import com.example.examplemod.rootimpact.armor.ArmorSetBonusHandler;
import net.minecraft.world.entity.player.Player;

/**
 * Лимит веса игрока.
 * <p>
 * Лимит = базовый лимит ({@code maxWeight}, по умолчанию 1000) x (1 + суммарный процентный бонус).
 * Все бонусы — только ПРОЦЕНТЫ от базового лимита (+15% = 1150, +25% = 1250), а не фиксированные прибавки.
 * Сейчас процентный бонус даёт комплект кожаной брони ({@link ArmorSetBonusHandler#weightLimitPercent}).
 * Метод чистый (зависит только от экипировки и конфига), поэтому одинаково работает на сервере и на клиенте (HUD).
 */
public final class WeightLimits {

    private WeightLimits() {
    }

    /** Базовый лимит без бонусов. */
    public static double baseLimit() {
        return RootImpactConfig.MAX_WEIGHT.getAsDouble();
    }

    /** Итоговый лимит веса игрока с учётом процентных бонусов. */
    public static double getMaxWeight(Player player) {
        return baseLimit() * (1.0D + ArmorSetBonusHandler.weightLimitPercent(player));
    }
}
