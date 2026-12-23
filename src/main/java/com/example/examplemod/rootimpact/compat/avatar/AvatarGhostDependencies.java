package com.example.examplemod.rootimpact.compat.avatar;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Единственная таблица рефлексивных зависимостей очистки призрака и её проверка при старте сервера
 * ({@link AvatarGhostGate#audit}). Проверяется не «имя встречается в байткоде», а реальное: класс загружается, поле/метод
 * найдены с точными типами, доступны ({@code setAccessible}), статические коллекции читаются и имеют ожидаемый тип,
 * у элементов есть поле-владелец нужного типа. Нативный {@code LavaMoat.cool(UUID)} дополнительно вызывается вхолостую со
 * случайным UUID (запись не найдётся — побочных эффектов нет). Остальные методы без подходящего безопасного объекта
 * вхолостую не вызываются: для них проверяются существование, статичность, типы параметров/результата и доступность.
 * Любой провал — несовместимость: {@code audit} останавливает сервер (при включённом Limited Lives).
 */
final class AvatarGhostDependencies {

    private static final String B = "com.avatarmod.bending.";
    private static final String E = "com.avatarmod.entity.";

    /** Статическая коллекция Avatar; {@code ownerClass/ownerField/ownerType} — элемент и его поле-владелец (если есть). */
    record Coll(String cls, String field, boolean map, String ownerClass, String ownerField, Class<?> ownerType, boolean sweep) {
    }

    static final Coll[] COLLECTIONS = {
            // универсальная очистка по владельцу элемента (sweep = true)
            new Coll(B + "flight.Hurl", "THROWN", true, B + "flight.Hurl$Thrown", "thrower", UUID.class, true),
            new Coll(B + "fire.SingleSpark", "LINGERING", false, B + "fire.SingleSpark$Lingering", "bender", UUID.class, true),
            new Coll(B + "avatar.Tectonics", "RIFTS", false, B + "avatar.Tectonics$Rift", "owner", UUID.class, true),
            new Coll(B + "avatar.IceFissure", "RIFTS", false, B + "avatar.IceFissure$Rift", "owner", UUID.class, true),
            new Coll(B + "fire.FireWhip", "FLUNG", true, B + "fire.FireWhip$Flung", "thrower", UUID.class, true),
            new Coll("com.avatarmod.entity.bison.BisonCalls", "WAITING", false, "com.avatarmod.entity.bison.BisonCalls$Waiting", "owner", UUID.class, true),
            new Coll(B + "earth.EarthShelter", "HAVENS", false, B + "earth.EarthShelter$Haven", "owner", UUID.class, true),
            new Coll(B + "metal.MetalShelter", "DOMES", false, B + "metal.MetalShelter$Dome", "owner", UUID.class, true),
            // особая очистка (sweep = false): нативные методы, см. AvatarGhostCleanup.neutralizeStructures
            new Coll(B + "earth.EarthWall", "STANDING", true, null, null, null, false),
            new Coll(B + "earth.Earthquake", "FISSURES", false, B + "earth.Earthquake$Fissure", "owner", UUID.class, false),
            new Coll(B + "lava.LavaMoat", "MOATS", true, null, null, null, false),
            new Coll(B + "sand.SinkingSands", "SINKS", true, B + "sand.SinkingSands$Sink", "bender", ServerPlayer.class, false),
            new Coll(B + "fire.WallOfFlames", "STANDING", true, null, null, null, false),
            new Coll(B + "avatar.AirSphere", "PRISONS", true, null, null, null, false),
            new Coll(B + "lightning.StormStrikes", "PENDING", false, null, null, null, false),
            new Coll(B + "earth.Burials", "BURIED", true, null, null, null, false),
            new Coll(B + "avatar.AvatarState", "SESSIONS", true, null, null, null, false),
    };

    /** Поля-владельцы неживых сущностей, удаляемых при очистке (имя простого класса -> поле, тип UUID). */
    static final String[][] ENTITY_OWNER_FIELDS = {
            {E + "AirVortexEntity", "ownerUuid"}, {E + "HurricaneEntity", "ownerUuid"}, {E + "TornadoEntity", "ownerUuid"},
            {E + "WaveEntity", "ownerId"}, {E + "PlantVineEntity", "owner"}, {E + "FallingTreeEntity", "feller"},
    };

    private AvatarGhostDependencies() {
    }

    static List<String> verify(ClassLoader loader) {
        List<String> problems = new ArrayList<>();
        for (Coll c : COLLECTIONS) {
            try {
                Class<?> owner = Class.forName(c.cls(), false, loader);
                Field f = owner.getDeclaredField(c.field());
                if (!Modifier.isStatic(f.getModifiers())) {
                    problems.add(c.cls() + "." + c.field() + " не статическое");
                    continue;
                }
                f.setAccessible(true);
                Object value = f.get(null);
                if (c.map() ? !(value instanceof Map<?, ?>) : !(value instanceof Collection<?>)) {
                    problems.add(c.cls() + "." + c.field() + " не " + (c.map() ? "Map" : "Collection") + ": "
                            + (value == null ? "null" : value.getClass().getName()));
                }
                if (c.ownerClass() != null) {
                    ownerField(loader, c.ownerClass(), c.ownerField(), c.ownerType(), problems);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                problems.add(c.cls() + "." + c.field() + ": " + e);
            }
        }
        for (String[] e : ENTITY_OWNER_FIELDS) {
            ownerField(loader, e[0], e[1], UUID.class, problems);
        }
        ownerField(loader, B + "earth.Earthquake$Fissure", "world", ServerLevel.class, problems);
        ownerField(loader, B + "earth.Earthquake$Fissure", "blocks", List.class, problems);

        method(loader, B + "earth.EarthWall$Wall", "lower", false, void.class, problems);
        method(loader, B + "earth.EarthWorks", "restore", true, void.class, problems, ServerLevel.class, BlockPos.class);
        method(loader, B + "earth.Burials", "smashFree", true, void.class, problems, ServerLevel.class, LivingEntity.class);
        method(loader, B + "avatar.AvatarRings", "dissolveAll", true, void.class, problems, ServerPlayer.class);
        method(loader, B + "avatar.AvatarState", "end", true, void.class, problems, ServerPlayer.class, boolean.class);
        method(loader, B + "air.Glider", "gliding", true, boolean.class, problems, Player.class);
        method(loader, B + "air.Glider", "fold", true, void.class, problems, ServerPlayer.class);
        Method cool = method(loader, B + "lava.LavaMoat", "cool", true, void.class, problems, UUID.class);
        try {
            Class<?> sink = Class.forName(B + "sand.SinkingSands$Sink", false, loader);
            method(loader, B + "sand.SinkingSands", "close", true, void.class, problems, sink);
        } catch (ReflectiveOperationException | LinkageError e) {
            problems.add("SinkingSands$Sink: " + e);
        }
        if (cool != null) {
            try {
                cool.invoke(null, UUID.randomUUID());
            } catch (InvocationTargetException | IllegalAccessException | RuntimeException e) {
                problems.add("LavaMoat.cool(UUID) вхолостую не выполнился: " + e);
            }
        }
        return problems;
    }

    private static void ownerField(ClassLoader loader, String cls, String name, Class<?> type, List<String> problems) {
        try {
            Class<?> c = Class.forName(cls, false, loader);
            for (Class<?> k = c; k != null; k = k.getSuperclass()) {
                try {
                    Field f = k.getDeclaredField(name);
                    f.setAccessible(true);
                    if (!type.isAssignableFrom(f.getType()) && !f.getType().isAssignableFrom(type)) {
                        problems.add(cls + "." + name + " имеет тип " + f.getType().getName() + ", ожидался " + type.getName());
                    }
                    return;
                } catch (NoSuchFieldException ignored) {
                    // выше по иерархии
                }
            }
            problems.add(cls + "." + name + " не найдено");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            problems.add(cls + "." + name + ": " + e);
        }
    }

    private static Method method(ClassLoader loader, String cls, String name, boolean isStatic, Class<?> ret,
                                 List<String> problems, Class<?>... params) {
        try {
            Method m = Class.forName(cls, false, loader).getDeclaredMethod(name, params);
            m.setAccessible(true);
            if (Modifier.isStatic(m.getModifiers()) != isStatic) {
                problems.add(cls + "." + name + (isStatic ? " не статический" : " статический"));
            }
            if (m.getReturnType() != ret) {
                problems.add(cls + "." + name + " возвращает " + m.getReturnType().getName());
            }
            return m;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            problems.add(cls + "." + name + ": " + e);
            return null;
        }
    }
}
