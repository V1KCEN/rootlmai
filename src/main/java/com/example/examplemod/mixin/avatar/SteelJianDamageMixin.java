package com.example.examplemod.mixin.avatar;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Изменяет исходные атрибуты только avatarmod:steel_jian.
 *
 * В AvatarMod 0.4.0.1 ModItems.<clinit>() вызывает SwordItem.createAttributes(...)
 * в порядке: War Fans (ordinal 0), Steel Jian (ordinal 1), Meteorite Sword (ordinal 2).
 * Для Steel Jian передаём baseAttackDamage=0 вместо 3. Железный Tier добавляет 2,
 * игрок имеет базовый ATTACK_DAMAGE=1: итог — 3 HP (1,5 сердца).
 */
@Pseudo
@Mixin(targets = "com.avatarmod.registry.ModItems", remap = false)
public abstract class SteelJianDamageMixin {

    @ModifyArg(
            method = "<clinit>()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/SwordItem;createAttributes(Lnet/minecraft/world/item/Tier;IF)Lnet/minecraft/world/item/component/ItemAttributeModifiers;",
                    ordinal = 1,
                    remap = true),
            index = 1,
            require = 1,
            remap = true)
    private static int root$steelJianAttackDamage(int originalAttackDamage) {
        return 0;
    }
}
