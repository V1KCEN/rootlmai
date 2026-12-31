package com.example.examplemod.rootimpact.armor.lastchance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.core.NonNullList;

/**
 * Smithing recipe that copies the base armor stack and adds only a durable set/piece marker.
 * Returning RecipeType.SMITHING makes it work in the vanilla smithing table.
 */
public final class LastChanceSmithingRecipe implements SmithingRecipe {
    private final Ingredient template;
    private final Ingredient base;
    private final Ingredient addition;
    private final String piece;

    public LastChanceSmithingRecipe(Ingredient template, Ingredient base, Ingredient addition, String piece) {
        this.template = template;
        this.base = base;
        this.addition = addition;
        this.piece = piece;
    }

    private EquipmentSlot expectedSlot() {
        return switch (piece) {
            case "helmet" -> EquipmentSlot.HEAD;
            case "chestplate" -> EquipmentSlot.CHEST;
            case "leggings" -> EquipmentSlot.LEGS;
            case "boots" -> EquipmentSlot.FEET;
            default -> null;
        };
    }

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        EquipmentSlot slot = expectedSlot();
        if (slot == null || !template.test(input.template()) || !base.test(input.base())
                || !addition.test(input.addition())) {
            return false;
        }
        if (!(input.base().getItem() instanceof ArmorItem armor)) return false;
        return armor.getEquipmentSlot() == slot && input.base().get(LastChanceContent.MARKER.get()) == null;
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        ItemStack result = input.base().copy();
        result.set(LastChanceContent.MARKER.get(),
                new LastChanceArmorMarker(LastChanceArmorMarker.SET_ID, piece));
        return result;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        Item item = switch (piece) {
            case "helmet" -> Items.LEATHER_HELMET;
            case "chestplate" -> Items.LEATHER_CHESTPLATE;
            case "leggings" -> Items.LEATHER_LEGGINGS;
            case "boots" -> Items.LEATHER_BOOTS;
            default -> Items.AIR;
        };
        ItemStack result = new ItemStack(item);
        if (item != Items.AIR) {
            result.set(LastChanceContent.MARKER.get(),
                    new LastChanceArmorMarker(LastChanceArmorMarker.SET_ID, piece));
        }
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(template);
        ingredients.add(base);
        ingredients.add(addition);
        return ingredients;
    }

    @Override public boolean isTemplateIngredient(ItemStack stack) { return template.test(stack); }
    @Override public boolean isBaseIngredient(ItemStack stack) { return base.test(stack); }
    @Override public boolean isAdditionIngredient(ItemStack stack) { return addition.test(stack); }
    @Override public boolean canCraftInDimensions(int width, int height) { return true; }
    @Override public RecipeType<?> getType() { return RecipeType.SMITHING; }
    @Override public RecipeSerializer<?> getSerializer() { return LastChanceContent.SMITHING_SERIALIZER.get(); }
    @Override public String getGroup() { return "last_chance"; }

    public Ingredient template() { return template; }
    public Ingredient base() { return base; }
    public Ingredient addition() { return addition; }
    public String piece() { return piece; }

    public static final class Serializer implements RecipeSerializer<LastChanceSmithingRecipe> {
        public static final MapCodec<LastChanceSmithingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("template").forGetter(LastChanceSmithingRecipe::template),
                Ingredient.CODEC.fieldOf("base").forGetter(LastChanceSmithingRecipe::base),
                Ingredient.CODEC.fieldOf("addition").forGetter(LastChanceSmithingRecipe::addition),
                Codec.STRING.fieldOf("piece").forGetter(LastChanceSmithingRecipe::piece)
        ).apply(instance, LastChanceSmithingRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, LastChanceSmithingRecipe> STREAM_CODEC =
                StreamCodec.composite(
                        Ingredient.CONTENTS_STREAM_CODEC, LastChanceSmithingRecipe::template,
                        Ingredient.CONTENTS_STREAM_CODEC, LastChanceSmithingRecipe::base,
                        Ingredient.CONTENTS_STREAM_CODEC, LastChanceSmithingRecipe::addition,
                        ByteBufCodecs.STRING_UTF8, LastChanceSmithingRecipe::piece,
                        LastChanceSmithingRecipe::new
                );

        @Override public MapCodec<LastChanceSmithingRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, LastChanceSmithingRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
