package com.example.examplemod.rootimpact.compat.avatar;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Confirms the five Koh injectors in the final class; with require = 0 a missed target is otherwise silent. */
public final class KohMixinPlugin implements IMixinConfigPlugin {
    private static volatile boolean applied;

    static boolean applied() { return applied; }

    @Override
    public void postApply(String targetClassName, ClassNode target, String mixinClassName, IMixinInfo info) {
        applied = calls(target, "hear", "root$kohBeforeHear") && calls(target, "hear", "root$kohChat")
                && calls(target, "awaken", "root$kohAwaken") && calls(target, "setMode", "root$kohMode")
                && calls(target, "say", "root$kohCustomSpeechOnly");
    }

    private static boolean calls(ClassNode target, String method, String handler) {
        for (MethodNode node : target.methods) {
            if (!node.name.equals(method)) continue;
            for (AbstractInsnNode insn : node.instructions) {
                if (insn instanceof MethodInsnNode call && call.name.contains(handler)) return true;
            }
        }
        return false;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode target, String mixinClassName, IMixinInfo info) {}
}
