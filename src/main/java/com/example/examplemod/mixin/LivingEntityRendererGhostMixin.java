package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.lives.ClientLivesData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Призраки у призраков (и у самого себя) отображаются с прозрачностью 50%: штатный translucent-тип рендера
 * и альфа 0x80 в цвете модели. Остальные игроки призраков вообще не видят (сервер не отправляет им сущность).
 * Инъекции необязательны ({@code require = 0}): если сигнатуры в сборке отличаются, призрак просто
 * рисуется непрозрачным, ничего не падает.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererGhostMixin<T extends LivingEntity, M extends EntityModel<T>> {

    private static final String RENDER =
            "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Unique
    private boolean root$ghost;

    @Inject(method = RENDER, at = @At("HEAD"), require = 0)
    private void root$detectGhost(T entity, float entityYaw, float partialTicks, PoseStack poseStack,
                                  MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        this.root$ghost = entity instanceof Player player && ClientLivesData.isGhostEntity(player.getUUID());
    }

    @Inject(method = "getRenderType", at = @At("RETURN"), cancellable = true, require = 0)
    private void root$translucentType(T entity, boolean bodyVisible, boolean translucent, boolean glowing,
                                      CallbackInfoReturnable<RenderType> cir) {
        if (this.root$ghost && bodyVisible) {
            @SuppressWarnings("unchecked")
            LivingEntityRenderer<T, M> self = (LivingEntityRenderer<T, M>) (Object) this;
            cir.setReturnValue(RenderType.entityTranslucent(self.getTextureLocation(entity)));
        }
    }

    @ModifyArg(
            method = RENDER,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"),
            index = 4,
            require = 0
    )
    private int root$halfAlpha(int color) {
        return this.root$ghost ? 0x80FFFFFF : color; // ARGB: альфа 50%
    }
}
