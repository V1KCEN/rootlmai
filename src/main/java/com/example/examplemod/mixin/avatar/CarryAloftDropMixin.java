package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarCarryAloftSync;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Carry Aloft, хук 2 (см. {@link AvatarCarryAloftSync}). Живёт в опциональном конфиге {@code examplemod.carryaloft.mixins.json}.
 * <p>
 * Цель проверена по байткоду avatarmod 0.1.0: {@code CarryAloft.drop(ServerPlayer, LivingEntity, Vec3)V} — единственная
 * перегрузка (static), вызывается из {@code Action.onEnd/letGo/hurl} и из {@code slam}. Первое, что делает метод:
 * {@code if (target.getVehicle() == player) { target.stopRiding(); showCarried(player); }}. Хук в начале метода шлёт пакет
 * только в противоположном случае (цель уже не едет на носителе) и ничего не меняет в самом методе. Когда цель ещё едет,
 * синхронизацию выполняет сам Avatar — дубликатов нет.
 * <p>
 * Типы в сигнатуре — имена Minecraft времени выполнения (как в остальных миксинах совместимости, {@code remap = false});
 * несовпадение даёт подавляемое Mixin'ом предупреждение (конфиг не required), а проверка плагина оставит функцию выключенной.
 * {@code require = 0} по той же причине, что и в {@code CarryAloftActionMixin}.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.flight.CarryAloft", remap = false)
public abstract class CarryAloftDropMixin {

    @Inject(method = "drop(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;)V",
            at = @At("HEAD"), remap = false, require = 0)
    private static void root$onDropEntry(ServerPlayer player, LivingEntity target, Vec3 momentum, CallbackInfo ci) {
        AvatarCarryAloftSync.onDropEntry(player, target);
    }
}
