package com.example.examplemod.rootimpact.scars;

import com.example.examplemod.ExampleMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Opens the admin-only scar editor on the client. */
public record ScarOpenPayload() implements CustomPacketPayload {
    public static final Type<ScarOpenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "scar_editor_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScarOpenPayload> CODEC =
            StreamCodec.unit(new ScarOpenPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
