package com.example.examplemod.rootimpact.content;

import com.example.examplemod.ExampleMod;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Клиентская регистрация отрисовки брошенного Порошка разоблачения (как снежок, со своей текстурой предмета). */
@EventBusSubscriber(modid = ExampleMod.MODID, value = Dist.CLIENT)
public final class ModContentClient {

    private ModContentClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModContent.REVELATION_POWDER_ENTITY.get(), ThrownItemRenderer::new);
    }
}
