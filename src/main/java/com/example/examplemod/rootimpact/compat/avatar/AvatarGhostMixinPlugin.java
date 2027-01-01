package com.example.examplemod.rootimpact.compat.avatar;

import org.objectweb.asm.Opcodes;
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
 * Плагин опционального конфига {@code examplemod.ghostbending.mixins.json}: после применения миксинов читает ИТОГОВЫЙ байткод
 * Avatar и подтверждает, что вызов обработчика стоит до первого исходного вызова метода (то есть выполняется до логики
 * активации). Вызовы сгенерированных Mixin-обработчиков других миксинов не считаются вызовами исходного Avatar-кода.
 * Результат читает {@link AvatarGhostGate#audit()}. Плагин не влияет на применение миксинов и не бросает
 * исключений; типы Minecraft/Avatar не использует (только JDK, ASM, Mixin API, slf4j).
 */
public final class AvatarGhostMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("RootImpact/GhostBendingMixin");
    private static final String CALLBACK_PACKAGE = "org/spongepowered/asm/mixin/injection/callback/";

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
        try {
            for (AvatarGhostVerification.Hook hook : AvatarGhostVerification.HOOKS) {
                if (mixinClassName.endsWith(hook.mixin())) {
                    report(hook.name(), verify(targetClass, hook.method(), hook.argCount(), hook.handler(), hook.head()));
                }
            }
        } catch (Throwable t) {
            LOGGER.error("Проверка хуков запрета бендинга призраков не выполнена ({})", mixinClassName, t);
        }
    }

    private static void report(String hook, String problem) {
        AvatarGhostVerification.record(hook, problem == null,
                problem == null ? "вызов обработчика — первый исходный вызов метода" : problem);
        LOGGER.info("Хук запрета бендинга призраков '{}': {}", hook, problem == null ? "подтверждён" : "НЕ подтверждён — " + problem);
    }

    /**
     * Должна быть ровно одна статическая версия метода с заданным числом параметров, содержащая ровно один вызов
     * обработчика. Для HEAD-хука проверяется, что до него нет вызовов исходного кода Avatar. Вызовы CallbackInfo
     * и сгенерированные Mixin-обработчики других миксинов пропускаются: они не являются исходной логикой Avatar.
     *
     * @return null, если подтверждено, иначе описание проблемы
     */
    static String verify(ClassNode cn, String name, int argCount, String handler, boolean head) {
        return verifyHead(cn, name, argCount, handler, head);
    }

    static String verifyHead(ClassNode cn, String name, int argCount, String handler, boolean head) {
        MethodNode target = null;
        for (MethodNode m : cn.methods) {
            if (m.name.equals(name) && (m.access & Opcodes.ACC_STATIC) != 0
                    && Type.getArgumentTypes(m.desc).length == argCount) {
                if (target != null) {
                    return "найдено несколько методов " + name + " с " + argCount + " параметрами";
                }
                target = m;
            }
        }
        if (target == null) {
            return "метод " + name + " (" + argCount + " параметров) не найден в итоговом классе";
        }
        AbstractInsnNode[] n = target.instructions.toArray();
        int calls = 0;
        int handlerIndex = -1;
        for (int i = 0; i < n.length; i++) {
            if (n[i] instanceof MethodInsnNode m && m.owner.equals(cn.name) && m.name.contains(handler)) {
                calls++;
                handlerIndex = i;
            }
        }
        if (head ? calls != 1 : calls < 1) {
            return "в " + name + " ожидался ровно один вызов обработчика " + handler + ", найдено " + calls;
        }
        for (int i = 0; head && i < handlerIndex; i++) {
            if (n[i] instanceof MethodInsnNode m
                    && !m.owner.startsWith(CALLBACK_PACKAGE)
                    // Другие миксины (например WeightMovementMixin) добавляют вызовы handler$... в тот же метод.
                    // Это внедрённые обработчики ROOT IMPACT, а не исходные вызовы Avatar; проверка должна идти дальше.
                    && !(m.owner.equals(cn.name) && m.name.startsWith("handler$"))) {
                return "до обработчика стоит исходный вызов " + m.owner + "." + m.name;
            }
        }
        return null;
    }
}
