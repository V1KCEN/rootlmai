package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Запрет бендинга призраков: исполнение-время для лечения/«холода» (Healing). {@code mend(ServerPlayer,LivingEntity,F)F} —
 * единственный путь прямого {@code heal} от бендера (вызывается действиями и SpiritWater), {@code chill(...)} накладывает
 * эффект CHILLED с атрибуцией бендера. Для призрака лечение 0, эффект не накладывается. Эффекты, наложенные ДО перехода, не
 * имеют сохранённого владельца и остаются (см. handoff).
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.healing.Healing", remap = false)
public abstract class GhostHealingMixin {

    @Inject(method = "mend(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/LivingEntity;F)F",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateMend(ServerPlayer healer, LivingEntity patient, float amount,
                                           CallbackInfoReturnable<Float> cir) {
        if (AvatarGhostGate.blocks(healer)) {
            cir.setReturnValue(0.0F);
        }
    }

    @Inject(method = "chill(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/LivingEntity;II)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateChill(ServerPlayer healer, LivingEntity patient, int a, int b, CallbackInfo ci) {
        if (AvatarGhostGate.blocks(healer)) {
            ci.cancel();
        }
    }
}
