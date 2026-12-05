package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.lives.LivesState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Игроки и призраки проходят друг сквозь друга: взаимное выталкивание с участием призрака отменяется. */
@Mixin(Entity.class)
public abstract class EntityGhostPushMixin {

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void root$noGhostPush(Entity other, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (LivesState.isGhost(self.getUUID()) || LivesState.isGhost(other.getUUID())) {
            ci.cancel();
        }
    }
}
