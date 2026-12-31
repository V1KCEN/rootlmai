package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Registers the addon-bundled Avatar translation as a forced, highest-priority built-in client pack. */
@EventBusSubscriber(modid = ExampleMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AvatarRussianResourcePack {
    private static final ResourceLocation PACK_ID = ResourceLocation.fromNamespaceAndPath(
            ExampleMod.MODID, "resourcepacks/avatarmod_ru");

    private AvatarRussianResourcePack() {
    }

    @SubscribeEvent
    public static void addAvatarRussianPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES || !AvatarCompat.isPresentAndSupported()) return;

        event.addPackFinders(PACK_ID, PackType.CLIENT_RESOURCES,
                Component.literal("ROOT IMPACT — AvatarMod RU"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        ExampleMod.LOGGER.info("Root Impact: встроенная русская локализация AvatarMod зарегистрирована (приоритет TOP).");
    }
}
