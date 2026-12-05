package com.example.examplemod.mixin;

import com.example.examplemod.forge.ForgeTier;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CrafterBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Автокрафтер (Crafter) не должен обходить требования кузницы: железные, алмазные и незеритовые вещи
 * нельзя создавать автоматическим крафтом. Рецепты, результат которых требует кузницу, считаются отсутствующими.
 * <p>
 * Инъекция необязательна ({@code require = 0}): если сигнатура метода в сборке отличается, миксин ничего не делает,
 * а не роняет запуск игры.
 */
@Mixin(CrafterBlock.class)
public class CrafterBlockMixin {

    @Inject(method = "getPotentialResults", at = @At("RETURN"), cancellable = true, require = 0)
    private static void root$blockForgeRecipes(Level level, CraftingInput input,
                                               CallbackInfoReturnable<Optional<RecipeHolder<CraftingRecipe>>> cir) {
        Optional<RecipeHolder<CraftingRecipe>> holder = cir.getReturnValue();
        if (holder == null || holder.isEmpty()) return;

        if (ForgeTier.getRequiredTier(holder.get().value().getResultItem(level.registryAccess()).getItem()) != null) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
