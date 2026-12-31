package com.example.examplemod.mixin.avatar;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Sets only Yakone's Curse's initial Insight unlock cost; its node layout and prerequisites remain unchanged. */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.blood.YakonesCurse", remap = false)
public abstract class YakonesCurseCostMixin {

    @ModifyArg(method = "<init>()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/avatarmod/bending/blood/YakonesCurse;node(IILjava/lang/String;II[II)Lcom/avatarmod/bending/technique/TreeNode;"),
            index = 5, remap = false, require = 0)
    private static int[] root$yakonesCurseCost(int[] originalCosts) {
        return new int[] {7};
    }
}
