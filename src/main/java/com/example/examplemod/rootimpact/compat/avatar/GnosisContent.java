package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Предмет «Гнозис»: хранит реальный сериализованный идентификатор элемента Avatar Bending Arts
 * (компонент {@code gnosis_element}, формат {@code namespace:path}); элемент НЕ определяется по названию или описанию.
 * Предмет регистрируется всегда (он безвреден без Avatar), но выдаёт доступ только при установленном Avatar.
 * Рецептов, лута и способов добычи нет; выдаётся командой администратора {@code /avatarri gnosis}.
 */
public final class GnosisContent {

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExampleMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExampleMod.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> ELEMENT =
            COMPONENTS.registerComponentType("gnosis_element",
                    builder -> builder.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));

    public static final DeferredItem<Item> GNOSIS = ITEMS.registerItem(
            "gnosis", GnosisItem::new, new Item.Properties().stacksTo(1));

    private GnosisContent() {
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
        ITEMS.register(modEventBus);
    }

    /** Предмет «Гнозис» с указанным элементом. */
    public static ItemStack create(ResourceLocation elementId) {
        ItemStack stack = new ItemStack(GNOSIS.get());
        stack.set(ELEMENT.get(), elementId);
        return stack;
    }

    /** Значение предиката модели {@code examplemod:element}; 0 — неизвестный элемент. */
    public static float modelVariant(ItemStack stack) {
        ResourceLocation id = elementOf(stack);
        if (id == null || !id.getNamespace().equals(AvatarCompat.MOD_ID)) return 0f;
        return switch (id.getPath()) {
            case "air" -> 0.1f;
            case "fire" -> 0.2f;
            case "earth" -> 0.3f;
            case "water" -> 0.4f;
            case "energybending" -> 0.5f;
            default -> 0f;
        };
    }

    /** Элемент, записанный в предмете; null, если это не Гнозис или данные отсутствуют. */
    public static ResourceLocation elementOf(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(GNOSIS.get())) return null;
        return stack.get(ELEMENT.get());
    }

    public static class GnosisItem extends Item {
        public GnosisItem(Properties properties) {
            super(properties);
        }

        @Override
        public Component getName(ItemStack stack) {
            ResourceLocation id = stack.get(ELEMENT.get());
            return id == null ? super.getName(stack)
                    : Component.translatable(this.getDescriptionId()).append(": " + id);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("tooltip.examplemod.gnosis"));
        }
    }
}
