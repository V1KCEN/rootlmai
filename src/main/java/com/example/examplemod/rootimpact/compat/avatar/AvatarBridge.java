package com.example.examplemod.rootimpact.compat.avatar;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Тонкий слой доступа к Avatar: Bending Arts через рефлексию — ROOT IMPACT не импортирует классы {@code com.avatarmod.*}
 * и не требует их при загрузке. Все имена проверены по байткоду avatarmod (внутренняя версия 0.1.0):
 * {@code BendingData.get(Player)}, {@code elements()}, {@code addElement/removeElement(Element)}, {@code spirit()},
 * поле {@code progress}, {@code Elements.get(ResourceLocation)}, {@code Element.id()}, {@code BendingManager.markDirty(ServerPlayer)},
 * {@code SpiritKind.byHost(int)}, {@code AvatarCycle.passOn(ServerPlayer, SpiritKind)}.
 * Создание бросает исключение, если структура не совпала — тогда совместимость отключается целиком.
 */
final class AvatarBridge {

    // Нативная прогрессия (проверено по байткоду): grantElement даёт стартовый Insight, бесплатные техники Tier I,
    // привязку к свободным слотам и синхронизацию; BendingData.addElement ничего из этого не делает.
    private Method grantElement, avatarStateActive, interruptAll, setCombatMode;
    private Method hasProgress, progressOf, level, xp, insight, mastered, tier, techniquesOf, node, startingTier;

    private final Method dataGet, dataElements, dataAdd, dataRemove, dataSpirit;
    private final Field progressField;
    private final Method elementsGet, elementId, markDirty, byHost, passOn;

    private AvatarBridge(Method dataGet, Method dataElements, Method dataAdd, Method dataRemove, Method dataSpirit,
                         Field progressField, Method elementsGet, Method elementId, Method markDirty,
                         Method byHost, Method passOn) {
        this.dataGet = dataGet;
        this.dataElements = dataElements;
        this.dataAdd = dataAdd;
        this.dataRemove = dataRemove;
        this.dataSpirit = dataSpirit;
        this.progressField = progressField;
        this.elementsGet = elementsGet;
        this.elementId = elementId;
        this.markDirty = markDirty;
        this.byHost = byHost;
        this.passOn = passOn;
    }

    static AvatarBridge create() throws ReflectiveOperationException {
        ClassLoader loader = AvatarBridge.class.getClassLoader();
        Class<?> bendingData = Class.forName("com.avatarmod.bending.BendingData", false, loader);
        Class<?> element = Class.forName("com.avatarmod.bending.Element", false, loader);
        Class<?> elements = Class.forName("com.avatarmod.bending.Elements", false, loader);
        Class<?> manager = Class.forName("com.avatarmod.bending.BendingManager", false, loader);
        Class<?> kind = Class.forName("com.avatarmod.spirit.SpiritKind", false, loader);
        Class<?> cycle = Class.forName("com.avatarmod.spirit.AvatarCycle", false, loader);

        Field progress = bendingData.getDeclaredField("progress");
        progress.setAccessible(true);
        if (!Map.class.isAssignableFrom(progress.getType())) {
            throw new NoSuchFieldException("BendingData.progress is not a Map");
        }
        AvatarBridge bridge = new AvatarBridge(
                bendingData.getMethod("get", Player.class),
                bendingData.getMethod("elements"),
                bendingData.getMethod("addElement", element),
                bendingData.getMethod("removeElement", element),
                bendingData.getMethod("spirit"),
                progress,
                elements.getMethod("get", ResourceLocation.class),
                element.getMethod("id"),
                manager.getMethod("markDirty", ServerPlayer.class),
                kind.getMethod("byHost", int.class),
                cycle.getMethod("passOn", ServerPlayer.class, kind));

        Class<?> progression = Class.forName("com.avatarmod.bending.Progression", false, loader);
        Class<?> state = Class.forName("com.avatarmod.bending.avatar.AvatarState", false, loader);
        Class<?> elementProgress = Class.forName("com.avatarmod.bending.ElementProgress", false, loader);
        Class<?> technique = Class.forName("com.avatarmod.bending.technique.Technique", false, loader);
        Class<?> techniques = Class.forName("com.avatarmod.bending.technique.Techniques", false, loader);
        Class<?> treeNode = Class.forName("com.avatarmod.bending.technique.TreeNode", false, loader);
        bridge.grantElement = progression.getMethod("grantElement", ServerPlayer.class, element, boolean.class);
        bridge.avatarStateActive = state.getMethod("active", ServerPlayer.class);
        bridge.interruptAll = manager.getMethod("interruptAll", ServerPlayer.class);
        bridge.setCombatMode = manager.getMethod("setCombatMode", ServerPlayer.class, boolean.class);
        bridge.hasProgress = bendingData.getMethod("hasProgress", element);
        bridge.progressOf = bendingData.getMethod("progress", element);
        bridge.level = elementProgress.getMethod("level");
        bridge.xp = elementProgress.getMethod("xp");
        bridge.insight = elementProgress.getMethod("insight");
        bridge.mastered = elementProgress.getMethod("isMastered");
        bridge.tier = elementProgress.getMethod("tier", technique);
        bridge.techniquesOf = techniques.getMethod("of", element);
        bridge.node = technique.getMethod("node");
        bridge.startingTier = treeNode.getMethod("startingTier");
        return bridge;
    }

    /** Штатная выдача элемента (без уведомления игрока). */
    void grant(ServerPlayer player, Object element) throws ReflectiveOperationException {
        grantElement.invoke(null, player, element, false);
    }

    boolean avatarStateActive(ServerPlayer player) throws ReflectiveOperationException {
        return (Boolean) avatarStateActive.invoke(null, player);
    }

    boolean hasProgress(Object data, Object element) throws ReflectiveOperationException {
        return (Boolean) hasProgress.invoke(data, element);
    }

    /**
     * Удаляет запись прогрессии, которую никогда не инициализировали штатно (след старой выдачи через addElement):
     * уровень 1, 0 опыта, 0 Insight, нет мастерства и тиров выше стартовых. Настоящий прогресс не затрагивается.
     * После этого grantElement заново выдаст стартовый Insight.
     */
    boolean dropUninitializedProgress(Object data, Object element) throws ReflectiveOperationException {
        if (!hasProgress(data, element)) return false;
        Object progress = progressOf.invoke(data, element);
        if ((Integer) level.invoke(progress) > 1 || (Float) xp.invoke(progress) > 0f
                || (Integer) insight.invoke(progress) != 0 || (Boolean) mastered.invoke(progress)) return false;
        for (Object technique : (List<?>) techniquesOf.invoke(null, element)) {
            if ((Integer) tier.invoke(progress, technique) > (Integer) startingTier.invoke(node.invoke(technique))) return false;
        }
        ((Map<?, ?>) progressField.get(data)).remove(element);
        return true;
    }

    /** После снятия элемента: прерывает активные техники и выключает стойку, если бендить больше нечем. */
    void afterRevoke(ServerPlayer player, Object data) throws ReflectiveOperationException {
        interruptAll.invoke(null, player);
        for (Object element : (List<?>) dataElements.invoke(data)) {
            Object progress = progressOf.invoke(data, element);
            for (Object technique : (List<?>) techniquesOf.invoke(null, element)) {
                if ((Integer) tier.invoke(progress, technique) > 0) return;
            }
        }
        setCombatMode.invoke(null, player, false);
    }

    Object data(Player player) throws ReflectiveOperationException {
        return dataGet.invoke(null, player);
    }

    /** Идентификаторы всех элементов, к которым у игрока сейчас есть доступ. */
    List<ResourceLocation> elementIds(Object data) throws ReflectiveOperationException {
        List<?> list = (List<?>) dataElements.invoke(data);
        List<ResourceLocation> ids = new ArrayList<>(list.size());
        for (Object element : list) {
            ids.add(idOf(element));
        }
        return ids;
    }

    ResourceLocation idOf(Object element) throws ReflectiveOperationException {
        return (ResourceLocation) elementId.invoke(element);
    }

    /** Элемент по идентификатору или null, если такого нет (неизвестный/повреждённый id). */
    Object elementById(ResourceLocation id) throws ReflectiveOperationException {
        return elementsGet.invoke(null, id);
    }

    boolean add(Object data, Object element) throws ReflectiveOperationException {
        return (Boolean) dataAdd.invoke(data, element);
    }

    boolean remove(Object data, Object element) throws ReflectiveOperationException {
        return (Boolean) dataRemove.invoke(data, element);
    }

    int spirit(Object data) throws ReflectiveOperationException {
        return (Integer) dataSpirit.invoke(data);
    }

    void markDirty(ServerPlayer player) throws ReflectiveOperationException {
        markDirty.invoke(null, player);
    }

    /** Передаёт Аватара (Raava или Vaatu — по хосту духа игрока) штатным методом AvatarCycle.passOn. */
    boolean passOn(ServerPlayer player, int spiritHost) throws ReflectiveOperationException {
        Object kind = byHost.invoke(null, spiritHost);
        if (kind == null) return false;
        passOn.invoke(null, player, kind);
        return true;
    }

    /** Полностью очищает карту прогрессии игрока (только для команды сброса). */
    void wipeProgress(Object data) throws ReflectiveOperationException {
        ((Map<?, ?>) progressField.get(data)).clear();
    }

    int progressSize(Object data) throws ReflectiveOperationException {
        return ((Map<?, ?>) progressField.get(data)).size();
    }
}
