package com.example.examplemod.rootimpact.lives;

import com.example.examplemod.ExampleMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/**
 * Состояние Limited Lives для клиента (HUD и отрисовка призраков): жизни/максимум, признак призрака,
 * оставшееся время призрака и (только для призраков) список UUID других призраков.
 * Сервер шлёт его раз в секунду; клиент ничего не решает сам.
 */
public record LivesSyncPayload(int lives, int max, boolean ghost, long remainingMillis, List<UUID> ghosts)
        implements CustomPacketPayload {

    public static final Type<LivesSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "lives_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LivesSyncPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LivesSyncPayload::lives,
            ByteBufCodecs.VAR_INT, LivesSyncPayload::max,
            ByteBufCodecs.BOOL, LivesSyncPayload::ghost,
            ByteBufCodecs.VAR_LONG, LivesSyncPayload::remainingMillis,
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), LivesSyncPayload::ghosts,
            LivesSyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
