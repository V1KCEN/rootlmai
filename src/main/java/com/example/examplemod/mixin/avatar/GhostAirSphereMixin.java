package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Запрет бендинга призраков: атрибуция «воздушной тюрьмы» ({@code AirSphere.imprison(LivingEntity,F)V}). Запись {@code Prison}
 * хранит только жертву. Вызов происходит синхронно внутри {@code tickAction}/{@code tryStart} бендера, чей игрок зафиксирован в
 * ограниченной по времени области ({@code AvatarGhostGate.enterScope}); владелец жертвы запоминается и при переходе в призрака
 * тюрьма снимается нативно (эффект AIR_BOUND + запись), без эвристик.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.avatar.AirSphere", remap = false)
public abstract class GhostAirSphereMixin {

    @Inject(method = "imprison(Lnet/minecraft/world/entity/LivingEntity;F)V", at = @At("TAIL"), remap = false, require = 0)
    private static void root$ghostNoteImprison(LivingEntity creature, float radius, CallbackInfo ci) {
        AvatarGhostGate.noteImprison(creature);
    }
}
