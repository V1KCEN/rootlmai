package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Запрет бендинга призраков: команды воздушному бизону. Единственный вызов {@code AirBisonEntity.ordered(I)V} во всём JAR —
 * приёмник пакета BisonOrder {@code ModNetworking.lambda$init$10(Payloads$BisonOrder, ServerPlayNetworking$Context)}. Тот, кто
 * отдаёт приказ, — рулящий пассажир или владелец, поэтому проверяется отправитель пакета ({@code Context.player()}), а не
 * бизон: приказы живых игроков и поведение бизона не затрагиваются.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.network.ModNetworking", remap = false)
public abstract class GhostBisonOrderMixin {

    @Inject(method = "lambda$init$10(Lcom/avatarmod/network/Payloads$BisonOrder;"
            + "Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$ghostGateBison(@Coerce Object payload, @Coerce Object context, CallbackInfo ci) {
        if (AvatarGhostGate.blocksSender(context)) {
            ci.cancel();
        }
    }
}
