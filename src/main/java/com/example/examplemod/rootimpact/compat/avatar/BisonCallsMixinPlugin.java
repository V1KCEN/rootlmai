package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Verifies that the optional BisonCalls regex hook was actually applied. */
public final class BisonCallsMixinPlugin implements IMixinConfigPlugin {
    private static final String TARGET = "com.avatarmod.entity.bison.BisonCalls";
    private static volatile boolean applied;

    static boolean applied() {
        return applied;
    }

    static void verify() {
        if (!applied) {
            try {
                Class.forName(TARGET, false, BisonCallsMixinPlugin.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError error) {
                AvatarCompat.fail("Bison Russian yip-yip", error);
            }
        }
        if (!applied) {
            AvatarCompat.fail("Bison Russian yip-yip",
                    new IllegalStateException("BisonCalls regex hook was not applied; original command remains available"));
        }
    }

    @Override
    public void postApply(String targetClassName, ClassNode target, String mixinClassName, IMixinInfo info) {
        // This config now has more than one optional target. Only the BisonCalls target
        // participates in the existing startup verification.
        if (TARGET.equals(targetClassName)) {
            applied = calls(target, "<clinit>", "root$addRussianYipYip");
        }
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
