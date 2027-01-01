package com.example.examplemod.rootimpact.armor.lastchance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Persistent identity attached when a Spire armor trim is applied to an armor piece. */
public record LastChanceArmorMarker(String setId, String pieceId) {
    public static final String SET_ID = "last_chance";

    public static final Codec<LastChanceArmorMarker> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("set").forGetter(LastChanceArmorMarker::setId),
            Codec.STRING.fieldOf("piece").forGetter(LastChanceArmorMarker::pieceId)
    ).apply(instance, LastChanceArmorMarker::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, LastChanceArmorMarker> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, LastChanceArmorMarker::setId,
                    ByteBufCodecs.STRING_UTF8, LastChanceArmorMarker::pieceId,
                    LastChanceArmorMarker::new
            );
}
