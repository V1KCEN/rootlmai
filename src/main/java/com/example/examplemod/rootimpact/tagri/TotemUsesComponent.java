package com.example.examplemod.rootimpact.tagri;

import com.example.examplemod.ExampleMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Data Component {@code totem_uses} для многоразового тотема бессмертия.
 * <p>
 * Хранит количество оставшихся использований тотема.
 * По умолчанию тотем имеет 3 использования.
 * <p>
 * Компонент сериализуется через {@link #CODEC} (NBT, сохранение мира) и
 * {@link #STREAM_CODEC} (сеть).
 */
public class TotemUsesComponent {

    /** DeferredRegister для Data Components мода */
    private static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExampleMod.MODID);

    /** Codec для сохранения в NBT (мир, сундуки, инвентари, перезапуск сервера) */
    public static final Codec<TotemUsesComponent> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.INT.fieldOf("uses").forGetter(TotemUsesComponent::uses)
            ).apply(instance, TotemUsesComponent::new)
    );

    /** StreamCodec для синхронизации по сети (клиент <-> сервер) */
    public static final StreamCodec<FriendlyByteBuf, TotemUsesComponent> STREAM_CODEC = StreamCodec.of(
            (buf, component) -> buf.writeVarInt(component.uses),
            buf -> new TotemUsesComponent(buf.readVarInt())
    );

    /** Регистрация Data Component {@code totem_uses} */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TotemUsesComponent>> TOTEM_USES =
            DATA_COMPONENTS.registerComponentType(
                    "totem_uses",
                    builder -> builder
                            .persistent(CODEC)
                            .networkSynchronized(STREAM_CODEC)
            );

    /** Стандартное количество использований тотема */
    public static final int DEFAULT_USES = 3;

    private final int uses;

    /**
     * Создаёт новый компонент с указанным количеством использований.
     *
     * @param uses количество оставшихся использований (должно быть >= 0)
     */
    public TotemUsesComponent(int uses) {
        this.uses = Math.max(0, uses);
    }

    /** {@return количество оставшихся использований тотема} */
    public int uses() {
        return uses;
    }

    /** {@return true, если тотем может быть использован еще раз} */
    public boolean canUse() {
        return uses > 0;
    }

    /** {@return новый компонент с уменьшенным количеством использований} */
    public TotemUsesComponent consumeOne() {
        return new TotemUsesComponent(uses - 1);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TotemUsesComponent that)) return false;
        return uses == that.uses;
    }

    @Override
    public int hashCode() {
        return uses;
    }

    @Override
    public String toString() {
        return "TotemUsesComponent{uses=" + uses + "}";
    }

    /**
     * Регистрирует Data Component на шине событий мода.
     * Должен вызываться из конструктора {@link ExampleMod}.
     *
     * @param modEventBus шина событий мода
     */
    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}