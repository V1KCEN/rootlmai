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

/** Verifies the two optional Avatar gameplay hooks after Mixin has merged them into their target classes. */
public final class AvatarGameplayMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("RootImpact/AvatarGameplayMixin");
    private static volatile Boolean tunnelingVerified;
    private static volatile String tunnelingDetail;
    private static volatile Boolean movementVerified;
    private static volatile String movementDetail;

    @Override public void onLoad(String mixinPackage) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        try {
            if (mixinClassName.endsWith("TunnelingActionMixin")) {
                String problem = verifyTunneling(targetClass);
                tunnelingVerified = problem == null;
                tunnelingDetail = problem == null ? "part() и drawVeins() перехвачены" : problem;
                LOGGER.info("Tunneling fix hooks: {}", problem == null ? "verified" : "NOT verified — " + problem);
            } else if (mixinClassName.endsWith("WeightMovementMixin")) {
                String problem = verifyMovement(targetClass);
                movementVerified = problem == null;
                movementDetail = problem == null ? "BendingManager.tryStart() перехвачен" : problem;
                LOGGER.info("Avatar movement restriction hook: {}", problem == null ? "verified" : "NOT verified — " + problem);
            }
        } catch (Throwable error) {
            String problem = "verification error: " + error;
            if (mixinClassName.endsWith("TunnelingActionMixin")) {
                tunnelingVerified = false;
                tunnelingDetail = problem;
            } else if (mixinClassName.endsWith("WeightMovementMixin")) {
                movementVerified = false;
                movementDetail = problem;
            }
            LOGGER.error("Avatar gameplay mixin verification failed for {}", mixinClassName, error);
        }
    }

    private static String verifyTunneling(ClassNode node) {
        MethodNode part = method(node, "part");
        MethodNode veins = method(node, "drawVeins");
        if (part == null) return "part(...) not found";
        if (veins == null) return "drawVeins(...) not found";
        if (!calls(part, node.name, "root$processTunnelBlock")) return "part(...) handler call missing";
        if (!calls(veins, node.name, "root$processVeins")) return "drawVeins(...) handler call missing";
        return null;
    }

    private static String verifyMovement(ClassNode node) {
        for (MethodNode candidate : node.methods) {
            if (candidate.name.equals("tryStart")
                    && candidate.desc.contains("Lcom/avatarmod/bending/BendingData;")
                    && calls(candidate, node.name, "root$blockMovement")) {
                return null;
            }
        }
        return "private five-argument BendingManager.tryStart(...) handler call missing";
    }

    private static MethodNode method(ClassNode node, String name) {
        for (MethodNode candidate : node.methods) {
            if (candidate.name.equals(name)) return candidate;
        }
        return null;
    }

    private static boolean calls(MethodNode method, String owner, String handlerName) {
        int count = 0;
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(owner)
                    && call.name.contains(handlerName)) count++;
        }
        return count == 1;
    }

    public static void audit() {
        LOGGER.info("Avatar gameplay mixin audit — Tunneling: {} ({}); movement: {} ({}).",
                tunnelingVerified, tunnelingDetail, movementVerified, movementDetail);
        if (!Boolean.TRUE.equals(tunnelingVerified) || !Boolean.TRUE.equals(movementVerified)) {
            LOGGER.warn("One or more Avatar gameplay compatibility hooks were not verified; check the preceding mixin log.");
        }
    }
}
