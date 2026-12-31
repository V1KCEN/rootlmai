package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.KohDialogueHooks;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * avatarmod 0.1.0 KohEntity. The common private say(Component, ServerPlayer, Component) method
 * queues every Avatar line; it is gated so only ROOT IMPACT dialogue reaches the speech queue.
 * hear() is still allowed to run its emotion/composure checks before the audience-chat hook.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.entity.koh.KohEntity", remap = false)
public abstract class KohDialogueMixin {

    @Inject(method = "hear", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void root$kohBeforeHear(ServerPlayer player, String message, CallbackInfo ci) {
        if (KohDialogueHooks.beforeHear(this, player, message)) ci.cancel();
    }

    @Inject(method = "hear", at = @At(value = "FIELD", target = "Lcom/avatarmod/entity/koh/KohMind$Talk;offered:Z",
            opcode = Opcodes.GETFIELD, ordinal = 0, remap = false), cancellable = true, remap = false, require = 0)
    private void root$kohChat(ServerPlayer player, String message, CallbackInfo ci) {
        if (KohDialogueHooks.chat(this, player, message)) ci.cancel();
    }

    @Inject(method = "awaken", at = @At(value = "FIELD", target = "Lcom/avatarmod/entity/koh/KohMind$Talk;warnedAt:J",
            opcode = Opcodes.PUTFIELD, remap = false), remap = false, require = 0)
    private void root$kohAwaken(ServerPlayer player, CallbackInfo ci) {
        KohDialogueHooks.awaken(this, player);
    }

    @Inject(method = "setMode", at = @At("HEAD"), remap = false, require = 0)
    private void root$kohMode(byte mode, CallbackInfo ci) {
        KohDialogueHooks.modeChanged(this, mode);
    }

    @Inject(method = "say(Lnet/minecraft/network/chat/Component;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/Component;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void root$kohCustomSpeechOnly(Component line, ServerPlayer recipient, Component note, CallbackInfo ci) {
        if (KohDialogueHooks.suppressDefaultSpeech(this, line)) ci.cancel();
    }
}
