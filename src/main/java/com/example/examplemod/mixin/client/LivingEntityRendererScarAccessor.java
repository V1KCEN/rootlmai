package com.example.examplemod.mixin.client;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** Accesses the layer list declared by LivingEntityRenderer without shadowing an inherited field. */
@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererScarAccessor {
    @Accessor("layers")
    List<RenderLayer<?, ?>> rootimpact$getLayers();
}
