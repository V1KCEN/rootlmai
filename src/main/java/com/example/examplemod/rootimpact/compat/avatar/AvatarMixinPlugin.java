package com.example.examplemod.rootimpact.compat.avatar;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Плагин опционального конфига {@code examplemod.carryaloft.mixins.json}: после применения миксинов читает ИТОГОВЫЙ класс
 * Avatar и подтверждает, что оба места внедрения Carry Aloft действительно есть в байткоде. Подтверждение — единственное, что
 * включает функцию (см. {@link AvatarCarryAloftSync#audit()}); маркер интерфейса или {@code require} этого не доказывают:
 * Mixin применяет интерфейсы/методы миксина (проход MAIN) до инжекторов, а при {@code require = 0} промах инжектора молчалив.
 * Mixin вызывает {@code postApply} отдельной фазой после всех проходов; для миксина, снятого из-за ошибки, она не вызывается —
 * тогда результат остаётся «не подтверждено».
 * <p>
 * Плагин НЕ влияет на применение миксинов (всегда {@code true}), не меняет класс и не бросает исключений. Он не должен
 * ссылаться на типы Minecraft/Avatar/{@code ExampleMod} (реентерабельность при подготовке миксинов), только на JDK, ASM,
 * Mixin API и slf4j.
 */
public final class AvatarMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("RootImpact/CarryAloftMixin");

    private static final String TICK_MIXIN = "CarryAloftActionMixin";
    private static final String DROP_MIXIN = "CarryAloftDropMixin";
    /** Имена обработчиков из миксинов; Mixin может добавить префикс к имени при слиянии, поэтому сравниваем по вхождению. */
    private static final String TICK_HANDLER = "root$onTargetLost";
    private static final String DROP_HANDLER = "root$onDropEntry";
    private static final String CALLBACK_PACKAGE = "org/spongepowered/asm/mixin/injection/callback/";

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null; // не переопределяем refmap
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
            if (mixinClassName.endsWith(TICK_MIXIN)) {
                String problem = verifyTick(targetClass);
                AvatarCarryAloftVerification.recordTick(problem == null,
                        problem == null ? "tick()V: PUTFIELD held -> вызов обработчика -> finish()V подтверждено" : problem);
                LOGGER.info("Carry Aloft tick-хук: {}", problem == null ? "подтверждён" : "НЕ подтверждён — " + problem);
            } else if (mixinClassName.endsWith(DROP_MIXIN)) {
                String problem = verifyDrop(targetClass);
                AvatarCarryAloftVerification.recordDrop(problem == null,
                        problem == null ? "drop(...): вызов обработчика в начале метода, до showCarried подтверждён" : problem);
                LOGGER.info("Carry Aloft drop-хук: {}", problem == null ? "подтверждён" : "НЕ подтверждён — " + problem);
            }
        } catch (Throwable t) {
            // Плагин никогда не должен ронять трансформацию класса; результат — «не подтверждено».
            String message = "ошибка проверки: " + t;
            if (mixinClassName.endsWith(TICK_MIXIN)) {
                AvatarCarryAloftVerification.recordTick(false, message);
            } else if (mixinClassName.endsWith(DROP_MIXIN)) {
                AvatarCarryAloftVerification.recordDrop(false, message);
            }
            LOGGER.error("Carry Aloft: проверка хука не выполнена ({})", mixinClassName, t);
        }
    }

    /**
     * Место 1. В {@code tick()V} должна быть ровно одна запись {@code held} (PUTFIELD), сразу за ней — ровно один вызов
     * обработчика (между ними допустимы только вызовы конструктора {@code CallbackInfo}, который генерирует сам Mixin),
     * и следующим исходным вызовом должен идти {@code finish()V}.
     *
     * @return null, если всё подтверждено, иначе описание проблемы
     */
    static String verifyTick(ClassNode cn) {
        MethodNode tick = findMethod(cn, "tick", "()V");
        if (tick == null) {
            return "метод tick()V не найден в итоговом классе";
        }
        AbstractInsnNode[] n = tick.instructions.toArray();
        int puts = 0;
        int putIndex = -1;
        for (int i = 0; i < n.length; i++) {
            if (n[i] instanceof FieldInsnNode f && f.getOpcode() == Opcodes.PUTFIELD
                    && f.name.equals("held") && f.desc.equals("Z") && f.owner.equals(cn.name)) {
                puts++;
                putIndex = i;
            }
        }
        if (puts != 1) {
            return "в tick()V ожидалась ровно одна запись held (PUTFIELD), найдено " + puts;
        }
        int calls = 0;
        int callIndex = -1;
        for (int i = 0; i < n.length; i++) {
            if (n[i] instanceof MethodInsnNode m && m.owner.equals(cn.name) && m.name.contains(TICK_HANDLER)) {
                calls++;
                callIndex = i;
            }
        }
        if (calls != 1) {
            return "в tick()V ожидался ровно один вызов обработчика " + TICK_HANDLER + ", найдено " + calls;
        }
        if (callIndex < putIndex) {
            return "вызов обработчика стоит ДО записи held, а должен быть сразу после неё";
        }
        for (int i = putIndex + 1; i < callIndex; i++) {
            if (n[i] instanceof MethodInsnNode m && !m.owner.startsWith(CALLBACK_PACKAGE)) {
                return "между записью held и вызовом обработчика стоит чужой вызов " + m.owner + "." + m.name;
            }
        }
        for (int i = callIndex + 1; i < n.length; i++) {
            if (n[i] instanceof MethodInsnNode m && !m.owner.startsWith(CALLBACK_PACKAGE)) {
                if (m.name.equals("finish") && m.desc.equals("()V")) {
                    return null;
                }
                return "после обработчика ожидался вызов finish()V, найден " + m.owner + "." + m.name + m.desc;
            }
        }
        return "после обработчика не найден вызов finish()V";
    }

    /**
     * Место 2. Должна быть ровно одна статическая {@code void drop(a, b, c)}; в ней ровно один вызов обработчика, он стоит
     * раньше любого исходного вызова метода (в Avatar первым идёт {@code target.getVehicle()}, то есть проверка, которую мы
     * дополняем), и исходный вызов {@code showCarried} остался на месте после него. Типы параметров не сравниваем — только
     * форму, чтобы проверка не зависела от маппингов.
     */
    static String verifyDrop(ClassNode cn) {
        List<MethodNode> candidates = new ArrayList<>();
        for (MethodNode m : cn.methods) {
            if (m.name.equals("drop") && (m.access & Opcodes.ACC_STATIC) != 0
                    && Type.getReturnType(m.desc) == Type.VOID_TYPE && Type.getArgumentTypes(m.desc).length == 3) {
                candidates.add(m);
            }
        }
        if (candidates.size() != 1) {
            return "ожидалась ровно одна статическая void drop(a, b, c), найдено " + candidates.size();
        }
        AbstractInsnNode[] n = candidates.get(0).instructions.toArray();
        int calls = 0;
        int handlerIndex = -1;
        for (int i = 0; i < n.length; i++) {
            if (n[i] instanceof MethodInsnNode m && m.owner.equals(cn.name) && m.name.contains(DROP_HANDLER)) {
                calls++;
                handlerIndex = i;
            }
        }
        if (calls != 1) {
            return "в drop(...) ожидался ровно один вызов обработчика " + DROP_HANDLER + ", найдено " + calls;
        }
        int firstOriginal = -1;
        int showCarried = 0;
        int showCarriedIndex = -1;
        for (int i = 0; i < n.length; i++) {
            if (n[i] instanceof MethodInsnNode m && i != handlerIndex && !m.owner.startsWith(CALLBACK_PACKAGE)) {
                if (firstOriginal < 0) {
                    firstOriginal = i;
                }
                if (m.owner.equals(cn.name) && m.name.equals("showCarried")) {
                    showCarried++;
                    showCarriedIndex = i;
                }
            }
        }
        if (firstOriginal < 0 || handlerIndex > firstOriginal) {
            return "вызов обработчика стоит не в начале drop(...) — раньше него есть исходный вызов";
        }
        if (showCarried != 1 || showCarriedIndex < handlerIndex) {
            return "исходный вызов showCarried отсутствует или стоит не после обработчика (найдено " + showCarried + ")";
        }
        return null;
    }

    private static MethodNode findMethod(ClassNode cn, String name, String desc) {
        for (MethodNode m : cn.methods) {
            if (m.name.equals(name) && m.desc.equals(desc)) {
                return m;
            }
        }
        return null;
    }
}
