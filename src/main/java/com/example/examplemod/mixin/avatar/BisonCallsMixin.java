package com.example.examplemod.mixin.avatar;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Adds Russian command recognition without replacing Avatar's original English YIP_YIP pattern. */
@Pseudo
@Mixin(targets = "com.avatarmod.entity.bison.BisonCalls", remap = false)
public abstract class BisonCallsMixin {

    @ModifyArg(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Ljava/util/regex/Pattern;compile(Ljava/lang/String;I)Ljava/util/regex/Pattern;",
            ordinal = 0, remap = false), index = 0, remap = false, require = 0)
    private static String root$addRussianYipYip(String regex) {
        return regex + "|(?iu:(?<!\\p{L})йип[ -]+йип(?!\\p{L}))";
    }
}
