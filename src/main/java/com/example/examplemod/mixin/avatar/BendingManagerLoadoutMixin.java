package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarLoadoutStore;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Recovers interrupted Avatar State arrangements before AvatarMod sends its initial player-data sync. */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.BendingManager", remap = false)
public abstract class BendingManagerLoadoutMixin {

    @Inject(method = "onJoin(Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("HEAD"), remap = false, require = 0)
    private static void root$recoverInterruptedLoadoutOnJoin(ServerPlayer player, CallbackInfo ci) {
        AvatarLoadoutStore.recoverInterrupted(player, false);
    }

    @Inject(method = "onRespawn(Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("HEAD"), remap = false, require = 0)
    private static void root$recoverInterruptedLoadoutOnRespawn(ServerPlayer player, CallbackInfo ci) {
        AvatarLoadoutStore.recoverInterrupted(player, false);
    }
}
