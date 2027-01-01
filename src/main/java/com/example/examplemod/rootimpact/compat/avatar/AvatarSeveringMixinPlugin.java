package com.example.examplemod.rootimpact.compat.avatar;

import org.objectweb.asm.Type;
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
 * Плагин опционального конфига {@code examplemod.severing.mixins.json}: после применения миксина читает ИТОГОВЫЙ байткод
 * {@code BendingSevering} и подтверждает, что в конструкторе ровно один вызов обработчика стоит сразу перед
 * {@code node(IILjava/lang/String;II[II)TreeNode} и возвращает {@code int[]}. Результат читает
 * {@link AvatarSeveringTier#audit()}. Плагин не влияет на применение миксинов и не бросает исключений.
 * <p>
 * Как и {@link AvatarMixinPlugin}, класс использует только JDK, ASM, Mixin API и slf4j (никаких типов Minecraft/Avatar/ExampleMod):
 * он загружается до игровых классов. Состояние по умолчанию — «не подтверждено» (null).
 */
public final class AvatarSeveringMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("RootImpact/SeveringMixin");
    private static final String MIXIN = "BendingSeveringTierMixin";
    private static final String DURATION_MIXIN = "BendingSeveringDurationMixin";
    private static volatile Boolean durationVerified;
    private static volatile String durationDetail;
    private static final String HANDLER = "root$severingCosts";
    private static final String NODE_DESC = "(IILjava/lang/String;II[II)Lcom/avatarmod/bending/technique/TreeNode;";

    /** null — проверка не выполнялась; иначе итог ({@link #detail} — пояснение или описание проблемы). */
    private static volatile Boolean verified;
    private static volatile String detail;

    static Boolean verified() {
        return verified;
    }

    static String detail() {
        return detail;
    }

    static Boolean durationVerified() {
        return durationVerified;
    }

    static String durationDetail() {
        return durationDetail;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (mixinClassName.endsWith(MIXIN)) {
            try {
                String problem = verifyConstructor(targetClass);
                verified = problem == null;
                detail = problem == null ? "<init>()V: обработчик стоит сразу перед node(...), массив цен заменён" : problem;
                LOGGER.info("Bending Severing tier-хук: {}", problem == null ? "подтверждён" : "НЕ подтверждён — " + problem);
            } catch (Throwable t) {
                verified = false;
                detail = "ошибка проверки: " + t;
                LOGGER.error("Bending Severing: проверка хука не выполнена", t);
            }
        } else if (mixinClassName.endsWith(DURATION_MIXIN)) {
            try {
                String problem = verifyDuration(targetClass);
                durationVerified = problem == null;
                durationDetail = problem == null ? "sever(): оба временных хука установлены" : problem;
                LOGGER.info("Bending Severing duration-хуки: {}", problem == null ? "подтверждены" : "НЕ подтверждены — " + problem);
            } catch (Throwable t) {
                durationVerified = false;
                durationDetail = "ошибка проверки: " + t;
                LOGGER.error("Bending Severing: проверка duration-хуков не выполнена", t);
            }
        }
    }

    static String verifyDuration(ClassNode cn) {
        MethodNode sever = null;
        for (MethodNode m : cn.methods) {
            if (m.name.equals("sever") && m.desc.endsWith(")V")
                    && Type.getArgumentTypes(m.desc).length == 1) {
                sever = m;
                break;
            }
        }
        if (sever == null) return "sever(LivingEntity;)V не найден";
        boolean refresh = false;
        boolean record = false;
        for (AbstractInsnNode insn : sever.instructions) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(cn.name)) {
                if (call.name.contains("root$refreshSevering")) refresh = true;
                if (call.name.contains("root$recordSevering")) record = true;
            }
        }
        if (!refresh) return "в sever() не найден root$refreshSevering";
        if (!record) return "в sever() не найден root$recordSevering";
        return null;
    }

    /** @return null, если подтверждено, иначе описание проблемы */
    static String verifyConstructor(ClassNode cn) {
        MethodNode init = null;
        for (MethodNode m : cn.methods) {
            if (m.name.equals("<init>") && m.desc.equals("()V")) {
                init = m;
            }
        }
        if (init == null) {
            return "конструктор <init>()V не найден в итоговом классе";
        }
        AbstractInsnNode[] n = init.instructions.toArray();
        int handlerIndex = -1;
        int handlers = 0;
        int nodeIndex = -1;
        int nodes = 0;
        for (int i = 0; i < n.length; i++) {
            if (n[i] instanceof MethodInsnNode m) {
                if (m.owner.equals(cn.name) && m.name.contains(HANDLER)) {
                    handlers++;
                    handlerIndex = i;
                    Type ret = Type.getReturnType(m.desc);
                    Type[] args = Type.getArgumentTypes(m.desc);
                    if (!ret.getDescriptor().equals("[I") || args.length != 1 || !args[0].getDescriptor().equals("[I")) {
                        return "обработчик имеет неожиданный дескриптор " + m.desc;
                    }
                } else if (m.name.equals("node") && m.desc.equals(NODE_DESC)) {
                    nodes++;
                    nodeIndex = i;
                }
            }
        }
        if (handlers != 1) {
            return "в конструкторе ожидался ровно один вызов обработчика " + HANDLER + ", найдено " + handlers;
        }
        if (nodes != 1) {
            return "в конструкторе ожидался ровно один вызов node" + NODE_DESC + ", найдено " + nodes;
        }
        if (handlerIndex > nodeIndex) {
            return "вызов обработчика стоит ПОСЛЕ node(...), а должен быть перед ним";
        }
        for (int i = handlerIndex + 1; i < nodeIndex; i++) {
            if (n[i] instanceof MethodInsnNode m) {
                return "между обработчиком и node(...) стоит чужой вызов " + m.owner + "." + m.name;
            }
        }
        return null;
    }
}
