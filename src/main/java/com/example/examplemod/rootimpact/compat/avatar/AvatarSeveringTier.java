package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * Проверки функции «Bending Severing: только Tier I, цена 5 Insight». Сама правка — миксин {@code BendingSeveringTierMixin};
 * здесь только диагностика, без импортов {@code com.avatarmod.*} (всё через рефлексию). Ничего не отключает: если миксин не
 * применился, Avatar просто работает как раньше, а в лог пишется понятное предупреждение.
 */
final class AvatarSeveringTier {

    private static final String SEVERING_CLASS = "com.avatarmod.bending.blood.BendingSevering";
    private static final String TECHNIQUES_CLASS = "com.avatarmod.bending.technique.Techniques";
    /** Должно совпадать с литералом в {@code BendingSeveringTierMixin}. */
    private static final int EXPECTED_COST = 5;

    private AvatarSeveringTier() {
    }

    /** Старт мода: подтверждение плагина (без инициализации классов Avatar). Не бросает исключений. */
    static void audit() {
        try {
            // initialize = false: класс проходит через миксины (postApply срабатывает здесь же), статические инициализаторы не запускаются.
            Class.forName(SEVERING_CLASS, false, AvatarSeveringTier.class.getClassLoader());
            Boolean ok = AvatarSeveringMixinPlugin.verified();
            if (ok == null || !ok) {
                ExampleMod.LOGGER.warn("Root Impact: ограничение Bending Severing (Tier I, {} Insight) НЕ активно: {}. "
                                + "Avatar работает без изменений; остальная совместимость работает. Смотрите предупреждения Mixin о конфиге {}.",
                        EXPECTED_COST, ok == null ? "проверка плагина не выполнялась" : AvatarSeveringMixinPlugin.detail(),
                        "examplemod.severing.mixins.json");
                return;
            }
            ExampleMod.LOGGER.info("Root Impact: Bending Severing — хук подтверждён байткодом ({}).", AvatarSeveringMixinPlugin.detail());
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

            boolean tiers = maxTier == 1 && tier1 == EXPECTED_COST && tier2 == 0 && Arrays.equals(costs, new int[] {EXPECTED_COST});
            // Исходные значения узла из байткода avatarmod 0.1.0 (колонка 1, ряд 1, organ_crush tier 2, уровень 12, стартовый тир 0).
            boolean untouched = column == 1 && row == 1 && requires != null && requires.toString().equals("avatarmod:organ_crush")
                    && requiresTier == 2 && minLevel == 12 && startingTier == 0;
            if (tiers && untouched) {
                ExampleMod.LOGGER.info("Root Impact: Bending Severing проверен на запущенном сервере: maxTier=1, cost(1)={}, cost(2)={}, "
                        + "остальные свойства узла исходные.", tier1, tier2);
            } else {
                ExampleMod.LOGGER.warn("Root Impact: Bending Severing НЕ соответствует ожиданию: maxTier={} costs={} cost(1)={} cost(2)={}; "
                                + "узел: column={} row={} requires={} requiresTier={} minLevel={} startingTier={}.",
                        maxTier, Arrays.toString(costs), tier1, tier2, column, row, requires, requiresTier, minLevel, startingTier);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ExampleMod.LOGGER.warn("Root Impact: проверка Bending Severing на запущенном сервере не выполнена.", e);
        }
    }
}
