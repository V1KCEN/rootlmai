package com.example.examplemod.mixin.client;

import com.example.examplemod.rootimpact.scars.ScarOverlayLayer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Inserts the scar overlay directly after the base skin and before armor/cape/item layers. */
@Mixin(PlayerRenderer.class)
public abstract class ScarPlayerRendererMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void rootimpact$addScarOverlay(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
        PlayerRenderer renderer = (PlayerRenderer) (Object) this;
        @SuppressWarnings("unchecked")
        List<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> layers =
                (List<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>>) (List<?>)
                        ((LivingEntityRendererScarAccessor) this).rootimpact$getLayers();
        layers.add(0, new ScarOverlayLayer(renderer));
    }
}
