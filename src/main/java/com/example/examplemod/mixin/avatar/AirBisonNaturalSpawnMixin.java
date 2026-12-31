package com.example.examplemod.mixin.avatar;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional AvatarMod hook: prevents natural worldgen spawn reasons, preserving eggs and commands. */
@Pseudo
@Mixin(targets = "com.avatarmod.entity.bison.AirBisonEntity", remap = false)
public abstract class AirBisonNaturalSpawnMixin {
    @Inject(method = "canSpawn", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void rootimpact$disableNaturalSpawn(EntityType<?> type, ServerLevelAccessor level,
                                                        MobSpawnType reason, BlockPos pos, RandomSource random,
                                                        CallbackInfoReturnable<Boolean> cir) {
        if (reason == MobSpawnType.NATURAL
                || reason == MobSpawnType.CHUNK_GENERATION
                || reason == MobSpawnType.STRUCTURE) {
            cir.setReturnValue(false);
        }
    }
}
