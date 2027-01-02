package com.example.examplemod.rootimpact.scars;

import com.example.examplemod.ExampleMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Requests the saved scar atlas for the typed in-game nickname. */
public record ScarRequestPayload(String playerName) implements CustomPacketPayload {
    public static final Type<ScarRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "scar_atlas_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScarRequestPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(16), ScarRequestPayload::playerName,
                    ScarRequestPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
