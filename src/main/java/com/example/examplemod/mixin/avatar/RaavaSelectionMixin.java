package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.RaavaSelectionHooks;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * avatarmod 0.1.0: hear(ServerPlayer, String)V takes applications; consider(...)Z is called only by raavaHears
 * and ends in the 12.5% roll, so Vaatu is untouched.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.entity.SpiritEntity", remap = false)
public abstract class RaavaSelectionMixin {

    @Inject(method = "hear", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void root$raavaHear(ServerPlayer player, String message, CallbackInfo ci) {
        if (RaavaSelectionHooks.onHear(this, player, message)) ci.cancel();
    }

    @ModifyArg(method = "raavaHears", at = @At(value = "INVOKE",
            target = "Lcom/avatarmod/spirit/SpiritMind;heart(Ljava/lang/String;)I", remap = false),
            index = 0, remap = false, require = 0)
    private String root$addRussianHeartTriggers(String message) {
        return com.example.examplemod.rootimpact.compat.avatar.RaavaSelection.withRussianHeartTriggers(message);
    }

    @Inject(method = "consider", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void root$noRandomChoice(CallbackInfoReturnable<Boolean> cir) {
        if (RaavaSelectionHooks.suppressRandomChoice()) cir.setReturnValue(false);
    }
}
