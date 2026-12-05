package com.example.examplemod.mixin;

import com.example.examplemod.rootimpact.armor.IronArmorWear;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Бонус 3/4 железной брони: возвращает часть потерянной прочности (см. {@link IronArmorWear}).
 * Измеряется фактическое изменение повреждения за вызов {@code hurtAndBreak}, поэтому Unbreaking и другие
 * модификаторы учитываются автоматически. Инъекции необязательны ({@code require = 0}): при другой сигнатуре
 * метода в сборке миксин ничего не делает, а не роняет запуск.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackHurtAndBreakMixin {

    private static final String HURT_AND_BREAK =
            "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V";

    @Shadow
    public abstract int getDamageValue();

    @Shadow
    public abstract void setDamageValue(int damage);

    @Unique
    private int root$damageBefore;

    @Inject(method = HURT_AND_BREAK, at = @At("HEAD"), require = 0)
    private void root$rememberDamage(int amount, ServerLevel level, ServerPlayer player,
                                     Consumer<Item> onBreak, CallbackInfo ci) {
        this.root$damageBefore = getDamageValue();
    }

    @Inject(method = HURT_AND_BREAK, at = @At("RETURN"), require = 0)
    private void root$refundIronWear(int amount, ServerLevel level, ServerPlayer player,
                                     Consumer<Item> onBreak, CallbackInfo ci) {
        if (player == null) return;
        ItemStack self = (ItemStack) (Object) this;
        if (self.isEmpty()) return; // предмет сломался

        int applied = getDamageValue() - this.root$damageBefore;
        int refund = IronArmorWear.refund(self, player, applied, this.root$damageBefore);
        if (refund > 0) {
            setDamageValue(Math.max(0, getDamageValue() - refund));
        }
    }
}
