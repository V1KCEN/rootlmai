package com.example.examplemod.mixin.avatar;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Bending Severing: сохраняет оба исходных тира; цена разблокировки Tier I — 14 Insight. Живёт в опциональном конфиге {@code examplemod.severing.mixins.json}.
 * <p>
 * Цель проверена по байткоду AvatarMod 0.4.0.1: конструктор {@code BendingSevering()} вызывает
 * {@code node(1, 1, "organ_crush", 2, 12, new int[]{4, 2}, 0)} (статический помощник {@code BloodTechnique.node}, в пуле констант
 * владелец {@code BendingSevering}) и передаёт результат в {@code super(...)}. {@code Technique.maxTier()} равен
 * {@code min(4, node.costs().length)}, а {@code Progression}, {@code ElementProgress}, команды и экран свитка (клиент)
 * читают только {@code maxTier()} и {@code TreeNode.cost(int)}. Поэтому достаточно заменить ОДИН аргумент вызова (массив
 * цен, индекс 5): остальные шесть аргументов (колонка, ряд, требование, его тир, мин. уровень, стартовый тир) остаются
 * исходными — узел не пересобирается по догадке. Один и тот же байткод работает и на сервере, и на клиенте.
 * <p>
 * Обработчик статический: вызов стоит до {@code super(...)}. Цена 14 продублирована в {@code AvatarSeveringTier} для проверки
 * на старте. {@code require = 0}: промах не роняет игру, его ловит плагин конфига (см. {@code AvatarSeveringMixinPlugin}).
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.blood.BendingSevering", remap = false)
public abstract class BendingSeveringTierMixin {

    @ModifyArg(method = "<init>()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/avatarmod/bending/blood/BendingSevering;node(IILjava/lang/String;II[II)Lcom/avatarmod/bending/technique/TreeNode;"),
            index = 5, remap = false, require = 0)
    private static int[] root$severingCosts(int[] originalCosts) {
        return new int[] {14, 2};
    }
}
