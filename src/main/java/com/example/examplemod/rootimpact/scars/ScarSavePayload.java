package com.example.examplemod.rootimpact.scars;

import com.example.examplemod.ExampleMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Sends a fixed-size 64x64 RGBA scar atlas from the administrator's editor to the server. */
public record ScarSavePayload(String playerName, byte[] pixels) implements CustomPacketPayload {
    public static final Type<ScarSavePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "scar_atlas_save"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScarSavePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(16), ScarSavePayload::playerName,
                    ByteBufCodecs.byteArray(ScarData.PIXEL_BYTES), ScarSavePayload::pixels,
                    ScarSavePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
