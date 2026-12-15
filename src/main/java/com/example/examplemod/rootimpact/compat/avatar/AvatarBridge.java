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
        return new AvatarBridge(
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
