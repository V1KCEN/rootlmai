package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * Проверки функции «Bloodbending: Yakone’s Curse costs 7 Insight; Bending Severing unlocks at 14 Insight and retains its Tier II upgrade cost». Сама правка — миксин {@code BendingSeveringTierMixin};
 * здесь только диагностика, без импортов {@code com.avatarmod.*} (всё через рефлексию). Ничего не отключает: если миксин не
 * применился, Avatar просто работает как раньше, а в лог пишется понятное предупреждение.
 */
final class AvatarSeveringTier {

    private static final String SEVERING_CLASS = "com.avatarmod.bending.blood.BendingSevering";
    private static final String TECHNIQUES_CLASS = "com.avatarmod.bending.technique.Techniques";
    /** Должно совпадать с литералом в {@code BendingSeveringTierMixin}. */
    private static final int EXPECTED_COST = 14;
    private static final int EXPECTED_UPGRADE_COST = 2;
    private static final int EXPECTED_YAKONES_COST = 7;

    private AvatarSeveringTier() {
    }

    /** Старт мода: подтверждение плагина (без инициализации классов Avatar). Не бросает исключений. */
    static void audit() {
        try {
            // initialize = false: класс проходит через миксины (postApply срабатывает здесь же), статические инициализаторы не запускаются.
            Class.forName(SEVERING_CLASS, false, AvatarSeveringTier.class.getClassLoader());
            Boolean ok = AvatarSeveringMixinPlugin.verified();
            if (ok == null || !ok) {
                ExampleMod.LOGGER.warn("Root Impact: изменение стоимости Bending Severing ({} Insight) НЕ подтверждено: {}. "
                                + "Avatar работает без изменений; остальная совместимость работает. Смотрите предупреждения Mixin о конфиге {}.",
                        EXPECTED_COST, ok == null ? "проверка плагина не выполнялась" : AvatarSeveringMixinPlugin.detail(),
                        "examplemod.severing.mixins.json");
                return;
            }
            ExampleMod.LOGGER.info("Root Impact: Bloodbending price hook — Bending Severing хук подтверждён байткодом ({}).", AvatarSeveringMixinPlugin.detail());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ExampleMod.LOGGER.warn("Root Impact: ограничение Bending Severing НЕ активно — класс {} недоступен или не совпал с ожидаемым. "
                    + "Остальная совместимость с Avatar работает.", SEVERING_CLASS, e);
        }
    }

    /**
     * Запуск сервера (реестр техник Avatar уже инициализирован): сверяет живой объект техники — maxTier, цены и неизменность
     * остальных свойств узла. Только логирует. Не бросает исключений.
     */
    static void verifyRuntime() {
        try {
            ClassLoader loader = AvatarSeveringTier.class.getClassLoader();
            Class<?> techniques = Class.forName(TECHNIQUES_CLASS, true, loader);
            Object technique = techniques.getMethod("get", ResourceLocation.class)
                    .invoke(null, ResourceLocation.fromNamespaceAndPath(AvatarCompat.MOD_ID, "bending_severing"));
            if (technique == null) {
                ExampleMod.LOGGER.warn("Root Impact: техника avatarmod:bending_severing не найдена в реестре — проверка пропущена.");
                return;
            }
            Object node = technique.getClass().getMethod("node").invoke(technique);
            Method cost = node.getClass().getMethod("cost", int.class);
            int[] costs = (int[]) node.getClass().getMethod("costs").invoke(node);
            int maxTier = (int) technique.getClass().getMethod("maxTier").invoke(technique);
            int tier1 = (int) cost.invoke(node, 1);
            int tier2 = (int) cost.invoke(node, 2);
            int column = (int) node.getClass().getMethod("column").invoke(node);
            int row = (int) node.getClass().getMethod("row").invoke(node);
            Object requires = node.getClass().getMethod("requires").invoke(node);
            int requiresTier = (int) node.getClass().getMethod("requiresTier").invoke(node);
            int minLevel = (int) node.getClass().getMethod("minLevel").invoke(node);
            int startingTier = (int) node.getClass().getMethod("startingTier").invoke(node);

            boolean tiers = maxTier == 2 && tier1 == EXPECTED_COST && tier2 == EXPECTED_UPGRADE_COST
                    && Arrays.equals(costs, new int[] {EXPECTED_COST, EXPECTED_UPGRADE_COST});
            // Исходные значения узла из байткода AvatarMod 0.4.0.1 (колонка 1, ряд 1, organ_crush tier 2, уровень 12, стартовый тир 0).
            boolean untouched = column == 1 && row == 1 && requires != null && requires.toString().equals("avatarmod:organ_crush")
                    && requiresTier == 2 && minLevel == 12 && startingTier == 0;
            if (tiers && untouched) {
                ExampleMod.LOGGER.info("Root Impact: Bending Severing проверен на запущенном сервере: maxTier=2, cost(1)={}, cost(2)={}, "
                        + "остальные свойства узла исходные.", tier1, tier2);
            } else {
                ExampleMod.LOGGER.warn("Root Impact: Bending Severing НЕ соответствует ожиданию: maxTier={} costs={} cost(1)={} cost(2)={}; "
                                + "узел: column={} row={} requires={} requiresTier={} minLevel={} startingTier={}.",
                        maxTier, Arrays.toString(costs), tier1, tier2, column, row, requires, requiresTier, minLevel, startingTier);
            }

            Object yakones = techniques.getMethod("get", ResourceLocation.class)
                    .invoke(null, ResourceLocation.fromNamespaceAndPath(AvatarCompat.MOD_ID, "yakones_curse"));
            if (yakones == null) {
                ExampleMod.LOGGER.warn("Root Impact: техника avatarmod:yakones_curse не найдена в реестре.");
            } else {
                Object yakonesNode = yakones.getClass().getMethod("node").invoke(yakones);
                int yakonesCost = (int) yakonesNode.getClass().getMethod("cost", int.class).invoke(yakonesNode, 1);
                int[] yakonesCosts = (int[]) yakonesNode.getClass().getMethod("costs").invoke(yakonesNode);
                if (yakonesCost == EXPECTED_YAKONES_COST && Arrays.equals(yakonesCosts, new int[] {EXPECTED_YAKONES_COST})) {
                    ExampleMod.LOGGER.info("Root Impact: Yakone's Curse проверена на запущенном сервере: unlock cost={} Insight.", yakonesCost);
                } else {
                    ExampleMod.LOGGER.warn("Root Impact: Yakone's Curse cost mismatch: cost(1)={} costs={}.", yakonesCost, Arrays.toString(yakonesCosts));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ExampleMod.LOGGER.warn("Root Impact: проверка Bending Severing на запущенном сервере не выполнена.", e);
        }
    }
}
