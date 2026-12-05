package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.lives.LivesService;
import com.example.examplemod.rootimpact.lives.LivesState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Призрак может открывать интерфейсы (сундуки, печи), но не может брать, класть и перемещать предметы:
 * любой клик по слотам (в том числе shift-клик, перетаскивание и цифровые клавиши) отменяется, а клиенту
 * отправляется актуальное содержимое меню.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuGhostMixin {

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void root$blockGhostClicks(int slotId, int button, ClickType clickType, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer && LivesService.enabled() && LivesState.isGhost(player.getUUID())) {
            ci.cancel();
            ((AbstractContainerMenu) (Object) this).broadcastFullState();
        }
    }
}
