package com.example.examplemod.mixin.avatar;

import com.avatarmod.bending.Element;
import com.example.examplemod.rootimpact.compat.avatar.AvatarGuards;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Сохранение прогрессии игрока: {@code BendingData.progress} остаётся единственным хранилищем (ничего не дублируется).
 * <ul>
 *   <li>{@code clearElements()}: вызов {@code Map.clear()} (очистка карты прогрессии) подавляется; список элементов и слоты
 *       очищаются как обычно;</li>
 *   <li>{@code resetProgress(Element)}: удаление записи прогрессии отменяется.</li>
 * </ul>
 * Полный сброс разрешён только административной команде ({@link AvatarGuards#wipeAllowed()}).
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.BendingData", remap = false)
public abstract class BendingDataMixin {

    @Redirect(method = "clearElements()V",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;clear()V", remap = false),
            remap = false, require = 0)
    private void root$keepProgressMap(Map<?, ?> progress) {
        if (AvatarGuards.wipeAllowed()) {
            progress.clear();
        }
    }

    @Inject(method = "resetProgress(Lcom/avatarmod/bending/Element;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void root$keepProgressOnReset(Element element, CallbackInfo ci) {
        if (!AvatarGuards.wipeAllowed()) {
            ci.cancel();
        }
    }
}
