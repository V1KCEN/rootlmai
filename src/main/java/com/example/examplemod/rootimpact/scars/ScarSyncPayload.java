package com.example.examplemod.rootimpact.scars;

import com.example.examplemod.ExampleMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Distributes a player's scar atlas to connected clients. */
public record ScarSyncPayload(String playerName, byte[] pixels) implements CustomPacketPayload {
    public static final Type<ScarSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "scar_atlas_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScarSyncPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(16), ScarSyncPayload::playerName,
                    ByteBufCodecs.byteArray(ScarData.PIXEL_BYTES), ScarSyncPayload::pixels,
                    ScarSyncPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
