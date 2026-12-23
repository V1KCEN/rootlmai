package com.example.examplemod.mixin.avatar;

import com.avatarmod.spirit.SpiritKind;
import com.example.examplemod.rootimpact.compat.avatar.AvatarAccessManager;
import com.example.examplemod.rootimpact.lives.LivesState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Совместимость с Avatar: Bending Arts, цикл Аватара ({@code com.avatarmod.spirit.AvatarCycle}). Все цели проверены по
 * байткоду avatarmod 0.1.0; {@code @Pseudo} + {@code require = 0}: без мода (или при другой структуре) миксин молча не
 * применяется. Типы {@code SpiritKind}/{@code Element} — compile-only заглушки (в JAR не попадают).
 * <ul>
 *   <li>{@code lambda$init$2(LivingEntity, DamageSource)} — слушатель смерти, который передавал Аватара (и Raava, и
 *       Vaatu через {@code DarkAvatar.is}) при ЛЮБОЙ смерти: отключён. Передача теперь происходит только при переходе в призрака.</li>
 *   <li>{@code begin(ServerPlayer, SpiritKind)} — игрок стал Аватаром (оба духа): возвращается история элементов.</li>
 *   <li>{@code seek(MinecraftServer, SpiritKind)} — выбор следующего Аватара: призраки Limited Lives исключаются
 *       (подменой проверки {@code isDeadOrDying} для кандидатов).</li>
 * </ul>
 */
@Pseudo
@Mixin(targets = "com.avatarmod.spirit.AvatarCycle", remap = false)
public abstract class AvatarCycleMixin {

    @Inject(method = "lambda$init$2(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void root$noAutomaticDeathTransfer(LivingEntity entity, DamageSource source, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "begin(Lnet/minecraft/server/level/ServerPlayer;Lcom/avatarmod/spirit/SpiritKind;)V",
            at = @At("RETURN"), remap = false, require = 0)
    private static void root$restoreHistoryAfterBegin(ServerPlayer player, SpiritKind kind, CallbackInfo ci) {
        AvatarAccessManager.restoreHistory(player);
    }

    @Redirect(method = "seek(Lnet/minecraft/server/MinecraftServer;Lcom/avatarmod/spirit/SpiritKind;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isDeadOrDying()Z", remap = false),
            remap = false, require = 0)
    private static boolean root$skipGhostCandidates(ServerPlayer player) {
        return player.isDeadOrDying() || LivesState.isGhost(player.getUUID());
    }
}
