package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Запрет бендинга призраков: атрибуция захоронений. {@code Burials.BURIED} хранит только жертву и мир; освобождается, когда
 * жертва перестала быть «зажатой блоками» ({@code encased}). После каждого {@code bury(LivingEntity)} владелец берётся из
 * ограниченной по времени области действия бендера ({@code AvatarGhostGate.enterScope}) — это вызовы из действий
 * (EarthSinking, Cooling). Вызовы из тиков структур (Earthquake, IceFissure, SinkingSands.pack) областью не покрыты и
 * остаются без владельца (см. handoff).
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.earth.Burials", remap = false)
public abstract class GhostBurialsMixin {

    @Inject(method = "bury(Lnet/minecraft/world/entity/LivingEntity;)V", at = @At("RETURN"), remap = false, require = 0)
    private static void root$ghostNoteBury(LivingEntity victim, CallbackInfo ci) {
        AvatarGhostGate.noteBury(victim);
    }
}
