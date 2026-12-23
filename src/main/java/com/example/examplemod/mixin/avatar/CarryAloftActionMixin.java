package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarCarryAloftSync;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Carry Aloft, хук 1 (см. {@link AvatarCarryAloftSync}). Живёт в опциональном конфиге {@code examplemod.carryaloft.mixins.json}.
 * <p>
 * Цель проверена по байткоду avatarmod 0.1.0: {@code CarryAloft$Action.tick()V} (protected) содержит ровно одну запись поля
 * {@code held} (PUTFIELD, смещение 150) — ветка «цель null / мертва / {@code getVehicle() != player}»; сразу за ней идёт
 * {@code finish()}, а {@code onEnd()} при {@code held == false} {@code drop()} не вызывает. Остальные записи {@code held}
 * ({@code seize/onEnd/letGo/hurl}) лежат в других методах и сюда не попадают, поэтому хук не срабатывает ни при ручном
 * отпускании, ни при броске, ни при слэме, ни при завершении через {@code finish()} внутри {@code tick()} (потеря полёта).
 * <p>
 * Обработчик принимает только {@code CallbackInfo} (без типов Minecraft), {@code require = 0} и без {@code allow}: при
 * {@code require >= 1} промах точки внедрения — это {@code InjectionError} (java.lang.Error), который Mixin превращает в
 * фатальный {@code MixinTransformerError} независимо от {@code "required": false}. Вместо этого применение подтверждает
 * {@code AvatarMixinPlugin.postApply} по итоговому байткоду; без подтверждения обработчик ничего не делает.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.flight.CarryAloft$Action", remap = false)
public abstract class CarryAloftActionMixin {

    @Inject(method = "tick()V",
            at = @At(value = "FIELD", target = "Lcom/avatarmod/bending/flight/CarryAloft$Action;held:Z",
                    opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER, remap = false),
            remap = false, require = 0)
    private void root$onTargetLost(CallbackInfo ci) {
        AvatarCarryAloftSync.onTargetLost(this);
    }
}
