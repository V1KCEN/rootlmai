package com.example.examplemod.mixin.avatar;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Второй автоматический путь передачи при смерти — Тёмный Аватар (Vaatu): {@code DarkAvatar.died(ServerPlayer, Entity)}
 * вызывает {@code AvatarCycle.passOn}/{@code sealAway}. Отключён целиком; передача Vaatu происходит только при переходе
 * в призрака. Ручные команды Avatar не затрагиваются.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.spirit.DarkAvatar", remap = false)
public abstract class DarkAvatarMixin {

    @Inject(method = "died(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$noAutomaticDeathTransfer(ServerPlayer player, Entity killer, CallbackInfo ci) {
        ci.cancel();
    }
}
