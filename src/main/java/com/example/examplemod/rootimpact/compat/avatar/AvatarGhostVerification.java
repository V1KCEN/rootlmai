package com.example.examplemod.rootimpact.compat.avatar;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Результаты проверки итогового байткода хуков запрета бендинга призраков. Пишет {@link AvatarGhostMixinPlugin}, читает
 * {@link AvatarGhostGate#audit()}. Только типы JDK (см. предупреждение в {@link AvatarCarryAloftVerification}).
 */
final class AvatarGhostVerification {

    /**
     * Описание хука: имя, класс-цель Avatar, метод, число параметров, фрагмент имени обработчика, миксин,
     * {@code head} — обработчик обязан стоять ПЕРВЫМ исходным вызовом (запрет до логики); иначе проверяется только наличие.
     */
    record Hook(String name, String targetClass, String method, int argCount, String handler, String mixin, boolean head) {
    }

    private static final String BM = "com.avatarmod.bending.BendingManager";
    private static final String HEAL = "com.avatarmod.bending.healing.Healing";

    /** Все обязательные хуки. Единственный источник правды для плагина и аудита. */
    static final Hook[] HOOKS = {
            new Hook("BendingManager.tryStart", BM, "tryStart", 5, "root$ghostGateStart", "GhostBendingManagerMixin", true),
            // Выход из области атрибуции: RETURN-инжекторы. Покрытие проверяется НАЛИЧИЕМ вызова (>= 1), а не числом возвратов:
            // итоговый метод содержит и возвраты, сгенерированные HEAD-отменой (в оригинале tryStart(5) — 17 areturn, tickAction — 2).
            new Hook("BendingManager.tryStart.scopeExit", BM, "tryStart", 5, "root$ghostScopeExitStart", "GhostBendingManagerMixin", false),
            new Hook("BendingManager.tickAction.scopeExit", BM, "tickAction", 3, "root$ghostScopeExitTick", "GhostBendingManagerMixin", false),
            new Hook("BendingManager.handleMartialInput", BM, "handleMartialInput", 2, "root$ghostGateMartial", "GhostBendingManagerMixin", true),
            new Hook("BendingManager.tickAction", BM, "tickAction", 3, "root$ghostGateTickAction", "GhostBendingManagerMixin", true),
            new Hook("BendingManager.allowDamage", BM, "allowDamage", 3, "root$ghostGateAllowDamage", "GhostBendingManagerMixin", true),
            new Hook("BendingManager.afterDamage", BM, "afterDamage", 5, "root$ghostGateAfterDamage", "GhostBendingManagerMixin", true),
            new Hook("BendingManager.grantFallGrace", BM, "grantFallGrace", 2, "root$ghostGateFallGrace", "GhostBendingManagerMixin", true),
            new Hook("Glider.gust", "com.avatarmod.bending.air.Glider", "gust", 1, "root$ghostGateGust", "GhostGliderMixin", true),
            new Hook("ElementPassives.tick", "com.avatarmod.bending.ElementPassives", "tick", 2, "root$ghostGatePassives", "GhostElementPassivesMixin", true),
            new Hook("ChiStrength.tick", "com.avatarmod.bending.ChiStrength", "tick", 2, "root$ghostGateChi", "GhostChiStrengthMixin", true),
            new Hook("WaterBoats.tick", "com.avatarmod.bending.water.WaterBoats", "tick", 2, "root$ghostGateBoats", "GhostWaterBoatsMixin", true),
            new Hook("Watering.canWater", "com.avatarmod.bending.water.Watering", "canWater", 1, "root$ghostGateWatering", "GhostWateringMixin", true),
            new Hook("AirbendingPassives.cushionFall", "com.avatarmod.bending.air.AirbendingPassives", "cushionFall", 2, "root$ghostGateCushion", "GhostAirbendingPassivesMixin", true),
            new Hook("Healing.mend", HEAL, "mend", 3, "root$ghostGateMend", "GhostHealingMixin", true),
            new Hook("Healing.chill", HEAL, "chill", 4, "root$ghostGateChill", "GhostHealingMixin", true),
            new Hook("StormStrikes.tick", "com.avatarmod.bending.lightning.StormStrikes", "tick", 1, "root$ghostGateStormTick", "GhostStormStrikesMixin", true),
            new Hook("StormStrikes.call", "com.avatarmod.bending.lightning.StormStrikes", "call", 2, "root$ghostNoteStorm", "GhostStormStrikesMixin", false),
            new Hook("AirSphere.imprison", "com.avatarmod.bending.avatar.AirSphere", "imprison", 2, "root$ghostNoteImprison", "GhostAirSphereMixin", false),
            new Hook("AvatarState.enter", "com.avatarmod.bending.avatar.AvatarState", "enter", 3, "root$ghostGateEnter", "GhostAvatarStateMixin", true),
            new Hook("AvatarState.strike", "com.avatarmod.bending.avatar.AvatarState", "strike", 2, "root$ghostGateStrike", "GhostAvatarStateMixin", true),
            new Hook("Burials.bury", "com.avatarmod.bending.earth.Burials", "bury", 1, "root$ghostNoteBury", "GhostBurialsMixin", false),
            new Hook("ModNetworking.BisonOrder", "com.avatarmod.network.ModNetworking", "lambda$init$10", 2, "root$ghostGateBison", "GhostBisonOrderMixin", true),
    };

    record Result(boolean verified, String detail) {
    }

    private static final Map<String, Result> RESULTS = new ConcurrentHashMap<>();

    /**
     * Mixin/Connector may load this class in a different ClassLoader from the NeoForge mod classes. In that case the
     * static RESULTS map is duplicated and the server audit cannot see postApply() results. java.lang.System and its
     * Properties object are bootstrap-loaded and shared by every ClassLoader in this JVM, so use them as the bridge.
     */
    private static final String SHARED_RESULT_PREFIX = "rootimpact.avatargate.mixin-result.";

    private AvatarGhostVerification() {
    }

    static void record(String hook, boolean verified, String detail) {
        String safeDetail = detail == null ? "" : detail;
        Result result = new Result(verified, safeDetail);
        RESULTS.put(hook, result);

        // Single property write is atomic with respect to Properties synchronization. The detail is Base64-encoded so
        // arbitrary diagnostic text cannot corrupt the status/detail separator.
        String payload = (verified ? "1:" : "0:")
                + Base64.getEncoder().encodeToString(safeDetail.getBytes(StandardCharsets.UTF_8));
        try {
            System.getProperties().setProperty(SHARED_RESULT_PREFIX + hook, payload);
        } catch (SecurityException ignored) {
            // Keep the local map as a fallback; audit will report a missing shared result rather than crash startup.
        }
    }

    static Result get(String hook) {
        try {
            String payload = System.getProperties().getProperty(SHARED_RESULT_PREFIX + hook);
            if (payload != null && payload.length() >= 2 && payload.charAt(1) == ':') {
                boolean verified = payload.charAt(0) == '1';
                String detail = new String(Base64.getDecoder().decode(payload.substring(2)), StandardCharsets.UTF_8);
                return new Result(verified, detail);
            }
        } catch (IllegalArgumentException | SecurityException ignored) {
            // Fall through to the local result. A malformed/missing cross-ClassLoader value is caught by the strict audit.
        }
        return RESULTS.get(hook);
    }
}
