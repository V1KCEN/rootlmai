package com.example.examplemod.mixin.avatar;

import com.avatarmod.bending.Element;
import com.example.examplemod.rootimpact.compat.avatar.AvatarAccessManager;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@code Progression.grantElement(ServerPlayer, Element, boolean)} — единственный вызывающий {@code BendingData.addElement}:
 * через него проходят рождение, команды, статус Аватара и другие законные выдачи. Здесь элемент записывается в историю
 * игрока, а Гнозис-пометка снимается (появился самостоятельный источник).
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.Progression", remap = false)
public abstract class ProgressionMixin {

    @Inject(method = "grantElement(Lnet/minecraft/server/level/ServerPlayer;Lcom/avatarmod/bending/Element;Z)V",
            at = @At("HEAD"), remap = false, require = 0)
    private static void root$recordGrant(ServerPlayer player, Element element, boolean flag, CallbackInfo ci) {
        AvatarAccessManager.onExternalGrant(player, element);
    }
}
