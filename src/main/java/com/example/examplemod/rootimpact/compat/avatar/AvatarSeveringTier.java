package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * Проверки Bloodbending: Yakone's Curse стоит 7 Insight; Bending Severing открывается за 14 Insight
 * и имеет только один тир. Tier II полностью удалён через BendingSeveringTierMixin.
 * Avatar-типы напрямую не импортируются: проверка выполняется через рефлексию.
 */
final class AvatarSeveringTier {

    private static final String SEVERING_CLASS = "com.avatarmod.bending.blood.BendingSevering";
    private static final String TECHNIQUES_CLASS = "com.avatarmod.bending.technique.Techniques";
    private static final int EXPECTED_COST = 14;
    private static final int EXPECTED_YAKONES_COST = 7;

    private AvatarSeveringTier() {
    }

    /** Проверяет, что optional Mixin действительно применился. Не бросает исключений. */
    static void audit() {
        try {
            Class.forName(SEVERING_CLASS, false, AvatarSeveringTier.class.getClassLoader());
            Boolean ok = AvatarSeveringMixinPlugin.verified();
            if (ok == null || !ok) {
                ExampleMod.LOGGER.warn("Root Impact: удаление Tier II у Bending Severing и цена Tier I ({} Insight) НЕ подтверждены: {}. "
                                + "Смотрите предупреждения Mixin о конфиге examplemod.severing.mixins.json.",
                        EXPECTED_COST, ok == null ? "проверка плагина не выполнялась" : AvatarSeveringMixinPlugin.detail());
                return;
            }
            ExampleMod.LOGGER.info("Root Impact: Bending Severing Mixin hook подтверждён: {}", AvatarSeveringMixinPlugin.detail());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ExampleMod.LOGGER.warn("Root Impact: изменение Bending Severing не подтверждено — класс {} недоступен или несовместим.",
                    SEVERING_CLASS, e);
        }
    }

    /** Сверяет фактические данные реестра на запущенном сервере: у техники должен быть ровно один тир. */
    static void verifyRuntime() {
        try {
            ClassLoader loader = AvatarSeveringTier.class.getClassLoader();
            Class<?> techniques = Class.forName(TECHNIQUES_CLASS, true, loader);
            Object technique = techniques.getMethod("get", ResourceLocation.class)
                    .invoke(null, ResourceLocation.fromNamespaceAndPath(AvatarCompat.MOD_ID, "bending_severing"));
            if (technique == null) {
                ExampleMod.LOGGER.warn("Root Impact: техника avatarmod:bending_severing не найдена в реестре.");
                return;
            }

            Object node = technique.getClass().getMethod("node").invoke(technique);
            Method cost = node.getClass().getMethod("cost", int.class);
            int[] costs = (int[]) node.getClass().getMethod("costs").invoke(node);
            int maxTier = (int) technique.getClass().getMethod("maxTier").invoke(technique);
            int tier1 = (int) cost.invoke(node, 1);

            int column = (int) node.getClass().getMethod("column").invoke(node);
            int row = (int) node.getClass().getMethod("row").invoke(node);
            Object requires = node.getClass().getMethod("requires").invoke(node);
            int requiresTier = (int) node.getClass().getMethod("requiresTier").invoke(node);
            int minLevel = (int) node.getClass().getMethod("minLevel").invoke(node);
            int startingTier = (int) node.getClass().getMethod("startingTier").invoke(node);

            boolean oneTierOnly = maxTier == 1 && tier1 == EXPECTED_COST
                    && Arrays.equals(costs, new int[] {EXPECTED_COST});
            boolean untouched = column == 1 && row == 1 && requires != null
                    && requires.toString().equals("avatarmod:organ_crush")
                    && requiresTier == 2 && minLevel == 12 && startingTier == 0;

            if (oneTierOnly && untouched) {
                ExampleMod.LOGGER.info("Root Impact: Bending Severing проверена: maxTier=1, cost(1)={} Insight; Tier II отсутствует.",
                        tier1);
            } else {
                ExampleMod.LOGGER.warn("Root Impact: Bending Severing НЕ соответствует ожиданию: maxTier={} costs={} cost(1)={}; "
                                + "узел: column={} row={} requires={} requiresTier={} minLevel={} startingTier={}.",
                        maxTier, Arrays.toString(costs), tier1, column, row, requires, requiresTier, minLevel, startingTier);
            }

            Object yakones = techniques.getMethod("get", ResourceLocation.class)
                    .invoke(null, ResourceLocation.fromNamespaceAndPath(AvatarCompat.MOD_ID, "yakones_curse"));
            if (yakones == null) {
                ExampleMod.LOGGER.warn("Root Impact: техника avatarmod:yakones_curse не найдена в реестре.");
            } else {
                Object yakonesNode = yakones.getClass().getMethod("node").invoke(yakones);
                int yakonesCost = (int) yakonesNode.getClass().getMethod("cost", int.class).invoke(yakonesNode, 1);
                int[] yakonesCosts = (int[]) yakonesNode.getClass().getMethod("costs").invoke(yakonesNode);
                if (yakonesCost == EXPECTED_YAKONES_COST
                        && Arrays.equals(yakonesCosts, new int[] {EXPECTED_YAKONES_COST})) {
                    ExampleMod.LOGGER.info("Root Impact: Yakone's Curse проверена: unlock cost={} Insight.", yakonesCost);
                } else {
                    ExampleMod.LOGGER.warn("Root Impact: Yakone's Curse cost mismatch: cost(1)={} costs={}.",
                            yakonesCost, Arrays.toString(yakonesCosts));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ExampleMod.LOGGER.warn("Root Impact: проверка Bloodbending на запущенном сервере не выполнена.", e);
        }
    }
}
