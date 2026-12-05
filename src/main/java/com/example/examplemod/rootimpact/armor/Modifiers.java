package com.example.examplemod.rootimpact.armor;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** Вспомогательные методы для временных (transient) модификаторов атрибутов без дублирования. */
final class Modifiers {

    private Modifiers() {
    }

    /**
     * Устанавливает модификатор с данным id или снимает его (amount == 0).
     * Один id — один модификатор, поэтому накопления при повторных вызовах не происходит.
     */
    static void set(LivingEntity entity, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) return;

        AttributeModifier existing = instance.getModifier(id);
        if (existing != null) {
            if (existing.amount() == amount) return;
            instance.removeModifier(id);
        }
        if (amount != 0.0D) {
            instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
