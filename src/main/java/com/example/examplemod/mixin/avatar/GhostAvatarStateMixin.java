package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Запрет бендинга призраков: Avatar State. {@code AvatarState.tick} (глобальный тик сессий) сам бьёт «угрозы» через
 * {@code strike} независимо от действий; {@code enter} — вход (действие, /bending, автовход). Для призрака оба блокируются;
 * уже существующая сессия завершается нативным {@code AvatarState.end(player,false)} (восстанавливает слоты техник).
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.avatar.AvatarState", remap = false)
public abstract class GhostAvatarStateMixin {

    @Inject(method = "enter(Lnet/minecraft/server/level/ServerPlayer;ZZ)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateEnter(ServerPlayer player, boolean controlled, boolean atWill, CallbackInfo ci) {
        if (AvatarGhostGate.blocks(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "strike(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateStrike(ServerPlayer player, LivingEntity target, CallbackInfo ci) {
        if (AvatarGhostGate.blocks(player)) {
            ci.cancel();
        }
    }
}
