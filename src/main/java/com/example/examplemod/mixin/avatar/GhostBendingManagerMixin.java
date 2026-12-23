package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Запрет бендинга призраков в {@code BendingManager} (цели проверены javap по avatarmod, fabric.mod.json 0.1.0):
 * <ul>
 *   <li>{@code tryStart(5 арг.)} — единственный {@code createAction}/{@code begin()}: старт любой техники. {@code null} = не
 *       стартовало. У живых заодно открывается «область действия» ({@link AvatarGhostGate#enterScope}) для атрибуции эффектов.</li>
 *   <li>{@code handleMartialInput} — удары боевых искусств.</li>
 *   <li>{@code tickAction} — выполнение-время: действие призрака не тикает и не производит эффекты (завершает его очистка).</li>
 *   <li>{@code allowDamage} / {@code afterDamage} — Fabric-обработчики урона: у призрака-жертвы Avatar-смягчение (защита от
 *       падения, щиты) отключено (ваниль), у призрака-атакующего послеударные эффекты не выполняются.</li>
 *   <li>{@code grantFallGrace} — {@code onEnd} прерванных действий выдаёт «благодать падения»; призраку не выдаётся.</li>
 * </ul>
 * {@code require = 0}: промах не роняет игру; применение подтверждают {@code AvatarGhostMixinPlugin} (байткод) и
 * {@code AvatarGhostGate.audit()} (загруженный класс); при промахе сервер останавливается (см. audit).
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.BendingManager", remap = false)
public abstract class GhostBendingManagerMixin {

    @Inject(method = "tryStart(Lnet/minecraft/server/level/ServerPlayer;Lcom/avatarmod/bending/BendingData;"
            + "Lcom/avatarmod/bending/BendingRuntime;Lcom/avatarmod/bending/technique/Technique;I)"
            + "Lcom/avatarmod/bending/technique/BendingAction;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateStart(ServerPlayer player, @Coerce Object data, @Coerce Object runtime,
                                            @Coerce Object technique, int tier, CallbackInfoReturnable<Object> cir) {
        if (AvatarGhostGate.blocks(player)) {
            cir.setReturnValue(null);
        } else {
            AvatarGhostGate.enterScope(player);
        }
    }

    @Inject(method = "tryStart(Lnet/minecraft/server/level/ServerPlayer;Lcom/avatarmod/bending/BendingData;"
            + "Lcom/avatarmod/bending/BendingRuntime;Lcom/avatarmod/bending/technique/Technique;I)"
            + "Lcom/avatarmod/bending/technique/BendingAction;",
            at = @At("RETURN"), remap = false, require = 0)
    private static void root$ghostScopeExitStart(CallbackInfoReturnable<Object> cir) {
        AvatarGhostGate.exitScope();
    }

    @Inject(method = "handleMartialInput(Lnet/minecraft/server/level/ServerPlayer;Z)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateMartial(ServerPlayer player, boolean heavy, CallbackInfo ci) {
        if (AvatarGhostGate.blocks(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "tickAction(Lnet/minecraft/server/level/ServerPlayer;Lcom/avatarmod/bending/BendingRuntime;"
            + "Lcom/avatarmod/bending/technique/BendingAction;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateTickAction(ServerPlayer player, @Coerce Object runtime, @Coerce Object action,
                                                 CallbackInfo ci) {
        if (AvatarGhostGate.blocks(player)) {
            ci.cancel();
        } else {
            AvatarGhostGate.enterScope(player);
        }
    }

    @Inject(method = "tickAction(Lnet/minecraft/server/level/ServerPlayer;Lcom/avatarmod/bending/BendingRuntime;"
            + "Lcom/avatarmod/bending/technique/BendingAction;)V",
            at = @At("RETURN"), remap = false, require = 0)
    private static void root$ghostScopeExitTick(CallbackInfo ci) {
        AvatarGhostGate.exitScope();
    }

    @Inject(method = "allowDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateAllowDamage(LivingEntity victim, DamageSource source, float amount,
                                                  CallbackInfoReturnable<Boolean> cir) {
        if (victim instanceof ServerPlayer player && AvatarGhostGate.blocks(player)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "afterDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FFZ)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateAfterDamage(LivingEntity victim, DamageSource source, float base, float taken,
                                                  boolean blocked, CallbackInfo ci) {
        if ((victim instanceof ServerPlayer vp && AvatarGhostGate.blocks(vp))
                || (source != null && source.getEntity() instanceof ServerPlayer ap && AvatarGhostGate.blocks(ap))) {
            ci.cancel();
        }
    }

    @Inject(method = "grantFallGrace(Lnet/minecraft/server/level/ServerPlayer;I)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateFallGrace(ServerPlayer player, int ticks, CallbackInfo ci) {
        if (AvatarGhostGate.blocks(player)) {
            ci.cancel();
        }
    }
}
