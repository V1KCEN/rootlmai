package com.example.examplemod.rootimpact.compat.avatar;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Verifies that the optional Glider Staff Mixin handlers were inserted.
 * This early-loaded plugin references only JDK, ASM, Mixin and SLF4J types.
 */
public final class GliderStaffMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("RootImpact/GliderStaffMixin");

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode target, String mixinClassName, IMixinInfo info) {}

    @Override
    public void postApply(String targetClassName, ClassNode target, String mixinClassName, IMixinInfo info) {
        try {
            if (mixinClassName.endsWith("GliderStaffStartMixin")) {
                log(methodCalls(target, "bornGifts", "rootimpact$preventFreeGliderStaff"),
                        "automatic Airbender Glider Staff grant", targetClassName);
            } else if (mixinClassName.endsWith("GliderStaffLootMixin")) {
                boolean chance = methodCalls(target, "lambda$init$1", "rootimpact$setBlueprintChance");
                boolean item = methodCalls(target, "lambda$init$1", "rootimpact$replaceStaffWithBlueprint");
                log(chance && item, "Taiga blueprint loot replacement (chance=" + chance + ", item=" + item + ")",
                        targetClassName);
            }
        } catch (Throwable error) {
            LOGGER.warn("Could not verify optional Glider Staff hook for {}: {}", targetClassName, error.toString());
        }
    }

    private static boolean methodCalls(ClassNode target, String methodName, String handlerName) {
        for (MethodNode method : target.methods) {
            if (!method.name.equals(methodName)) continue;
            for (AbstractInsnNode instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call
                        && call.owner.equals(target.name)
                        && call.name.contains(handlerName)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void log(boolean applied, String description, String targetClassName) {
        if (applied) {
            LOGGER.info("Verified optional hook: {} ({})", description, targetClassName);
        } else {
            LOGGER.warn("Optional hook NOT verified: {} ({})", description, targetClassName);
        }
    }
}
