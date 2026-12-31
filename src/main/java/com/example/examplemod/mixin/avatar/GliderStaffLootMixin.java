package com.example.examplemod.mixin.avatar;

import com.example.examplemod.rootimpact.content.ModContent;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * AvatarMod's ModLoot.lambda$init$1 adds one direct Glider Staff pool to
 * minecraft:chests/village/village_taiga_house at 20%. Replace only that
 * pool's item and chance, leaving all other structure loot untouched.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.registry.ModLoot", remap = false)
public abstract class GliderStaffLootMixin {

    @ModifyArg(
            method = "lambda$init$1",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/storage/loot/predicates/LootItemRandomChanceCondition;randomChance(F)Lnet/minecraft/world/level/storage/loot/predicates/LootItemCondition$Builder;",
                    ordinal = 0,
                    remap = false
            ),
            index = 0,
            require = 0,
            remap = false
    )
    private static float rootimpact$setBlueprintChance(float originalChance) {
        return 0.03F;
    }

    @ModifyArg(
            method = "lambda$init$1",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/storage/loot/entries/LootItem;lootTableItem(Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/level/storage/loot/entries/LootPoolSingletonContainer$Builder;",
                    ordinal = 0,
                    remap = false
            ),
            index = 0,
            require = 0,
            remap = false
    )
    private static ItemLike rootimpact$replaceStaffWithBlueprint(ItemLike originalItem) {
        return ModContent.AIR_NOMAD_BLUEPRINT.get();
    }
}
