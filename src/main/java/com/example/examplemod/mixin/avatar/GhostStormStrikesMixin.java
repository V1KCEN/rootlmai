package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Запрет бендинга призраков: отложенные удары молнии ({@code StormStrikes.PENDING}). Запись {@code Pending} хранит только цель
 * (UUID) и таймер — владельца нет, а единственный вызывающий {@code StormStrikes.call} — команда /bending. Поэтому владелец
 * фиксируется в момент {@code call} из источника команды ({@code AvatarGhostGate.Events.onCommand} выставляет его на тот же
 * тик; не эвристика по близости). Перед каждым выполнением {@code tick} записи призраков удаляются.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.lightning.StormStrikes", remap = false)
public abstract class GhostStormStrikesMixin {

    @Inject(method = "call(Lnet/minecraft/world/entity/Entity;I)V", at = @At("TAIL"), remap = false, require = 0)
    private static void root$ghostNoteStorm(Entity target, int delay, CallbackInfo ci) {
        AvatarGhostGate.noteStorm();
    }

    @Inject(method = "tick(Lnet/minecraft/server/MinecraftServer;)V", at = @At("HEAD"), remap = false, require = 0)
    private static void root$ghostGateStormTick(MinecraftServer server, CallbackInfo ci) {
        AvatarGhostGate.purgeStorms();
    }
}
