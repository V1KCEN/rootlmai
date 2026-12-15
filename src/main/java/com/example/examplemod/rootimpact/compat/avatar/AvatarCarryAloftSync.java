package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Carry Aloft (avatarmod:carry_aloft): синхронизация списка пассажиров носителя, когда цель перестала ехать на нём не через
 * штатный {@code drop()}.
 * <p>
 * Причина (проверено по байткоду avatarmod 0.1.0): {@code CarryAloft.showCarried(ServerPlayer)} шлёт самому носителю
 * {@code ClientboundSetPassengersPacket(носитель)} — ваниль не рассылает игроку изменения его же пассажиров, поэтому Avatar
 * делает это вручную в {@code seize()} и в {@code drop()}, но в {@code drop()} — только если цель ещё едет на носителе
 * ({@code target.getVehicle() == player}). Клиент носителя остаётся с устаревшим пассажиром в двух случаях, два хука:
 * <ol>
 *   <li><b>Хук 1</b> ({@link #onTargetLost}): в {@code CarryAloft$Action.tick()} сразу после единственной записи
 *       {@code held = false} (цель пропала/мертва/не едет на носителе) идёт {@code finish()}, а {@code onEnd()} при
 *       {@code held == false} {@code drop()} не вызывает. Здесь делаем то, что сделал бы {@code drop()}: снимаем цель с носителя,
 *       если она формально ещё едет (мертва, но не удалена), снимаем эффект CARRIED и синхронизируем пассажиров. Импульс
 *       {@code setDeltaMovement(momentum)}, сброс падения и {@code grantFallGrace} — механика отпускания, а не очистка;
 *       для самостоятельно освободившейся цели они намеренно не применяются.</li>
 *   <li><b>Хук 2</b> ({@link #onDropEntry}): в начале {@code CarryAloft.drop()}. Если цель уже не едет на носителе, штатный код
 *       пропускает {@code showCarried} — шлём пакет сами. Условие — ровно отрицание условия Avatar в той же точке, поэтому на
 *       один вызов {@code drop()} приходится не более одного пакета (либо Avatar, либо хук). Очистка в самом {@code drop()}
 *       не затрагивается.</li>
 * </ol>
 * Дубликатов нет по построению: {@code onEnd/letGo/hurl} сбрасывают {@code held} ДО вызова {@code drop()} и сами проверяют его,
 * {@code finish()} идемпотентен, а хук 1 срабатывает только при {@code held == true} в {@code tick()}.
 * <p>
 * Функция включена только если ({@link #audit()}) совпала структура классов Avatar И плагин {@link AvatarMixinPlugin}
 * положительно подтвердил оба места внедрения в итоговом байткоде. Иначе хуки ничего не делают (поведение Avatar как раньше),
 * а в лог пишется ошибка. Класс не импортирует {@code com.avatarmod.*}: доступ к полям Avatar — через рефлексию.
 */
public final class AvatarCarryAloftSync {

    private static final String ACTION_CLASS = "com.avatarmod.bending.flight.CarryAloft$Action";
    private static final String CARRIER_CLASS = "com.avatarmod.bending.flight.CarryAloft";
    private static final String EFFECTS_CLASS = "com.avatarmod.registry.ModEffects";

    private record Access(Field target, Method player) {
    }

    private static volatile Access access;
    private static volatile boolean active;
    private static Holder<MobEffect> carriedEffect;
    private static boolean carriedEffectResolved;

    private AvatarCarryAloftSync() {
    }

    /** true, только если функция подтверждена полностью. */
    public static boolean isActive() {
        return active;
    }

    /**
     * Включает функцию, только если выполнено всё: структура классов Avatar (рефлексия) И подтверждение обоих мест внедрения
     * плагином миксинов. Вызывается один раз из {@link AvatarCompat#init()}, когда совместимость включена. Не бросает исключений.
     */
    static void audit() {
        active = false;
        access = null;
        try {
            ClassLoader loader = AvatarCarryAloftSync.class.getClassLoader();
            // initialize = false: класс загружается и проходит через миксины (postApply срабатывает здесь же, синхронно),
            // но статические инициализаторы Avatar не запускаются.
            Class<?> action = Class.forName(ACTION_CLASS, false, loader);
            Class<?> carrier = Class.forName(CARRIER_CLASS, false, loader);

            Field target = action.getDeclaredField("target");
            if (!LivingEntity.class.isAssignableFrom(target.getType())) {
                throw new NoSuchFieldException("CarryAloft$Action.target не LivingEntity");
            }
            Field held = action.getDeclaredField("held");
            if (held.getType() != boolean.class) {
                throw new NoSuchFieldException("CarryAloft$Action.held не boolean");
            }
            Method player = action.getMethod("player");
            if (!ServerPlayer.class.isAssignableFrom(player.getReturnType())) {
                throw new NoSuchMethodException("BendingAction.player() не возвращает ServerPlayer");
            }
            Method tick = action.getDeclaredMethod("tick");
            if (tick.getReturnType() != void.class) {
                throw new NoSuchMethodException("CarryAloft$Action.tick() не void");
            }
            // Тот же дескриптор, что у обработчика хука 2: заодно проверяет, что рантайм-имена Minecraft в Avatar совпадают с нашими.
            Method drop = carrier.getDeclaredMethod("drop", ServerPlayer.class, LivingEntity.class, Vec3.class);
            Method showCarried = carrier.getDeclaredMethod("showCarried", ServerPlayer.class);
            if (!Modifier.isStatic(drop.getModifiers()) || drop.getReturnType() != void.class
                    || !Modifier.isStatic(showCarried.getModifiers())) {
                throw new NoSuchMethodException("CarryAloft.drop/showCarried не static void");
            }

            AvatarCarryAloftVerification.Result tickSite = AvatarCarryAloftVerification.tick();
            AvatarCarryAloftVerification.Result dropSite = AvatarCarryAloftVerification.drop();
            boolean tickOk = tickSite != null && tickSite.verified();
            boolean dropOk = dropSite != null && dropSite.verified();
            if (!tickOk || !dropOk) {
                ExampleMod.LOGGER.error("Root Impact: синхронизация пассажиров Carry Aloft НЕ активна. Хук 1 (tick, после held=false): {}. "
                                + "Хук 2 (drop, начало метода): {}. Поведение Avatar не изменено; побег цели не синхронизируется с клиентом носителя. "
                                + "Ищите предупреждения Mixin о конфиге {} выше в логе.",
                        describe(tickSite), describe(dropSite), "examplemod.carryaloft.mixins.json");
                return;
            }
            target.setAccessible(true);
            access = new Access(target, player);
            active = true;

            try {
                Class.forName(EFFECTS_CLASS, false, loader).getField("CARRIED");
            } catch (ReflectiveOperationException e) {
                ExampleMod.LOGGER.warn("Root Impact: ModEffects.CARRIED не найден — эффект CARRIED при побеге цели снят не будет "
                        + "(синхронизация пассажиров работает).", e);
            }
            ExampleMod.LOGGER.info("Root Impact: синхронизация пассажиров Carry Aloft активна. Хук 1: {}. Хук 2: {}.",
                    tickSite.detail(), dropSite.detail());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            active = false;
            access = null;
            ExampleMod.LOGGER.error("Root Impact: синхронизация пассажиров Carry Aloft НЕ активна — структура классов Avatar "
                    + "не совпала с ожидаемой. Остальная совместимость с Avatar работает.", e);
        }
    }

    private static String describe(AvatarCarryAloftVerification.Result r) {
        return r == null
                ? "не подтверждён (миксин не применялся или был отброшен Mixin'ом до postApply)"
                : (r.verified() ? "подтверждён" : "не подтверждён: " + r.detail());
    }

    /**
     * Хук 1: вызывается из {@code CarryAloft$Action.tick()} сразу после {@code held = false}. На этот момент цель уже не едет на
     * носителе (или мертва/удалена). {@code action} — экземпляр {@code CarryAloft$Action}.
     */
    public static void onTargetLost(Object action) {
        Access a = access;
        if (!active || a == null) {
            return;
        }
        try {
            if (!(a.player().invoke(action) instanceof ServerPlayer carrier)) {
                return;
            }
            LivingEntity target = a.target().get(action) instanceof LivingEntity t ? t : null;
            if (target != null) {
                // Как первая часть drop(): цель мертва/невалидна, но формально ещё едет на носителе — снимаем её, чтобы
                // отправляемый список пассажиров был итоговым. Цель, слезшую сама, не трогаем и обратно не сажаем.
                if (target.getVehicle() == carrier) {
                    target.stopRiding();
                }
                // Как drop(): эффект CARRIED ставит само действие (для мобов), drop() снимает его безусловно.
                Holder<MobEffect> effect = carriedEffect();
                if (effect != null) {
                    target.removeEffect(effect);
                }
            }
            syncPassengers(carrier);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            AvatarCompat.fail("Carry Aloft: хук 1 (tick)", e);
        }
    }

    /**
     * Хук 2: вызывается в начале {@code CarryAloft.drop(player, target, momentum)}. Штатный код делает
     * {@code stopRiding + showCarried} только при {@code target.getVehicle() == player}; здесь — ровно противоположный случай.
     * Исключения не должны выходить наружу: хук исполняется внутри метода Avatar.
     */
    public static void onDropEntry(ServerPlayer player, LivingEntity target) {
        if (!active || player == null || target == null) {
            return; // при null штатный код Avatar сам не справится — не вмешиваемся
        }
        try {
            if (target.getVehicle() == player) {
                return; // Avatar сам снимет цель и отправит пакет
            }
            syncPassengers(player);
        } catch (RuntimeException | LinkageError e) {
            AvatarCompat.fail("Carry Aloft: хук 2 (drop)", e);
        }
    }

    /** Как {@code showCarried()}: итоговый список пассажиров носителя — на клиент самого носителя. В закрытое соединение не пишем. */
    private static void syncPassengers(ServerPlayer carrier) {
        ServerGamePacketListenerImpl connection = carrier.connection;
        if (connection != null && connection.isAcceptingMessages()) {
            connection.send(new ClientboundSetPassengersPacket(carrier));
            ExampleMod.LOGGER.debug("Root Impact: Carry Aloft — список пассажиров {} синхронизирован.", carrier.getGameProfile().getName());
        }
    }

    /** {@code ModEffects.CARRIED} — читается лениво при первой очистке (к этому моменту реестр Avatar уже инициализирован). */
    @SuppressWarnings("unchecked")
    private static Holder<MobEffect> carriedEffect() {
        if (!carriedEffectResolved) {
            carriedEffectResolved = true;
            try {
                Class<?> effects = Class.forName(EFFECTS_CLASS, true, AvatarCarryAloftSync.class.getClassLoader());
                if (effects.getField("CARRIED").get(null) instanceof Holder<?> holder) {
                    carriedEffect = (Holder<MobEffect>) holder;
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                AvatarCompat.fail("ModEffects.CARRIED", e);
            }
        }
        return carriedEffect;
    }
}
