package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarLoadoutStore;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps AvatarMod's temporary native slot snapshot independent from the player's saved Avatar State loadout. */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.avatar.AvatarState", remap = false)
public abstract class AvatarStateLoadoutMixin {

    @Inject(method = "enter(Lnet/minecraft/server/level/ServerPlayer;ZZ)V",
            at = @At("HEAD"), remap = false, require = 0)
    private static void root$beginAvatarLoadoutTransition(ServerPlayer player, boolean controlled, boolean atWill, CallbackInfo ci) {
        AvatarLoadoutStore.beforeEnter(player);
    }

    @Inject(method = "enter(Lnet/minecraft/server/level/ServerPlayer;ZZ)V",
            at = @At("TAIL"), remap = false, require = 0)
    private static void root$applySavedAvatarLoadout(ServerPlayer player, boolean controlled, boolean atWill, CallbackInfo ci) {
        AvatarLoadoutStore.afterEnter(player);
    }

    @Inject(method = "end(Lnet/minecraft/server/level/ServerPlayer;Z)V",
            at = @At("HEAD"), remap = false, require = 0)
    private static void root$saveAvatarLoadout(ServerPlayer player, boolean forced, CallbackInfo ci) {
        AvatarLoadoutStore.beforeEnd(player);
    }

    @Inject(method = "end(Lnet/minecraft/server/level/ServerPlayer;Z)V",
            at = @At("RETURN"), remap = false, require = 0)
    private static void root$restoreNormalLoadout(ServerPlayer player, boolean forced, CallbackInfo ci) {
        AvatarLoadoutStore.afterEnd(player);
    }
}
