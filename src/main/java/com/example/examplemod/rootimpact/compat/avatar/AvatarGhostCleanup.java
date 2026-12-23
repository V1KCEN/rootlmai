package com.example.examplemod.rootimpact.compat.avatar;

import com.example.examplemod.ExampleMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.Projectile;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Идемпотентная очистка последствий бендинга Avatar у призрака (без удаления прогрессии/изученного). Вызывается только
 * из серверного тика (не из событий смерти — чтобы не менять коллекции Avatar во время их обхода). Не импортирует
 * {@code com.avatarmod.*}: рефлексия; все зависимости заранее проверяет {@link AvatarGhostDependencies}.
 * <p>
 * <b>Отказы:</b> структурные (нет класса/метода/поля, доступ, неверный тип) — это несовместимость:
 * {@link AvatarGhostGate#reportIncompatible} (сервер будет остановлен при включённом Lives); исключение внутри вызванного
 * метода Avatar — операционная ошибка: ERROR в лог (не чаще раза в минуту), шаг повторится при следующей очистке.
 * <ol>
 *   <li>Сессия Avatar State — нативный {@code AvatarState.end(player,false)} (восстанавливает слоты техник) и кольца
 *       {@code AvatarRings.dissolveAll}; действия — {@code interruptAll} (см. {@link AvatarGhostGate}).</li>
 *   <li>Модификаторы атрибутов с пространством имён {@code avatarmod}; чужие/ванильные не трогаются.</li>
 *   <li>Сущности: неживые сущности Avatar призрака — снаряды (владелец {@code Projectile}) и сущности из
 *       {@link AvatarGhostDependencies#ENTITY_OWNER_FIELDS}; владелец разрешается по цепочке (до 4 звеньев, без циклов).
 *       Живые сущности ({@code LivingEntity}: бизон, духи, проекции, фигуры) НЕ удаляются: проверено по байткоду — бизон
 *       автономен (приказы призрака блокирует пакет, урон блокирует атрибуция), тело проекции само удаляется без действия,
 *       песчаная фигура безобидна, духи/Ко не принадлежат игроку.</li>
 *   <li>Структуры и очереди — {@link #neutralizeStructures}; статус-эффекты и захоронения — по записанному владельцу.</li>
 * </ol>
 */
final class AvatarGhostCleanup {

    private static final String NAMESPACE = AvatarCompat.MOD_ID;
    private static final String BASE = "com.avatarmod.bending.";
    private static final Set<String> OWNER_NAMES = Set.of("owner", "ownerUuid", "ownerId", "bender", "thrower", "caster",
            "feller");
    private static final Set<String> CASTER_ENTITY_CLASSES = Set.of("AirVortexEntity", "HurricaneEntity", "TornadoEntity",
            "WaveEntity", "PlantVineEntity", "FallingTreeEntity");

    private record EffectKey(UUID victim, ResourceLocation effect) {
    }

    /** жертва воздушной тюрьмы -> бендер (миксин imprison). */
    private static final Map<UUID, UUID> IMPRISONED = bounded(2048);
    /** жертва захоронения -> бендер (миксин bury; только вызовы из действий). */
    private static final Map<UUID, UUID> BURIED_BY = bounded(2048);
    /** (жертва, эффект avatarmod) -> наложивший игрок (MobEffectEvent.Added + область действия). */
    private static final Map<EffectKey, UUID> EFFECT_BY = bounded(8192);
    /** запись отложенной молнии -> владелец команды ({@link AvatarGhostGate#CONSOLE} для консоли). */
    private static final Map<Object, UUID> STORMS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Class<?>, Field[]> OWNER_FIELDS = new ConcurrentHashMap<>();
    private static final Map<String, Field> STATIC_FIELDS = new ConcurrentHashMap<>();
    private static volatile Field projectileOwnerUuid;
    private static volatile boolean projectileFieldTried;
    private static long lastWarn;

    private AvatarGhostCleanup() {
    }

    private static <K> Map<K, UUID> bounded(int cap) {
        return Collections.synchronizedMap(new LinkedHashMap<K, UUID>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, UUID> eldest) {
                return size() > cap;
            }
        });
    }

    // ------------------------------------------------------------ модификаторы

    /** Лёгкий шаг (каждые несколько тиков): снятие модификаторов Avatar. */
    static void sweepModifiers(ServerPlayer player) {
        try {
            for (Holder.Reference<Attribute> holder : (Iterable<Holder.Reference<Attribute>>) BuiltInRegistries.ATTRIBUTE.holders()::iterator) {
                AttributeInstance instance = player.getAttribute(holder);
                if (instance == null) {
                    continue;
                }
                for (AttributeModifier modifier : new ArrayList<>(instance.getModifiers())) {
                    if (NAMESPACE.equals(modifier.id().getNamespace())) {
                        instance.removeModifier(modifier.id());
                    }
                }
            }
        } catch (RuntimeException e) {
            fail("снятие модификаторов", e);
        }
    }

    /** Полная очистка (при входе в призрака и периодически). */
    static void full(MinecraftServer server, ServerPlayer player) {
        UUID id = player.getUUID();
        AvatarGhostGate.terminateActions(player, true);
        endAvatarState(player);
        sweepModifiers(player);
        try {
            Entity vehicle = player.getVehicle();
            if (vehicle != null && isAvatar(vehicle)) {
                player.stopRiding();
            }
        } catch (RuntimeException e) {
            fail("спешивание", e);
        }
        foldGlider(player);
        neutralizeEntities(server, id);
        sweepStaticEffects(id);
        neutralizeStructures(server, player);
        releaseBurials(server, id);
        releaseEffects(server, id);
    }

    private static boolean isAvatar(Entity entity) {
        return NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace());
    }

    private static void foldGlider(ServerPlayer player) {
        try {
            Class<?> glider = Class.forName(BASE + "air.Glider", false, AvatarGhostCleanup.class.getClassLoader());
            Method gliding = glider.getMethod("gliding", net.minecraft.world.entity.player.Player.class);
            if (Boolean.TRUE.equals(gliding.invoke(null, player))) {
                glider.getMethod("fold", ServerPlayer.class).invoke(null, player);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail("складывание глайдера", e);
        }
    }

    // ------------------------------------------------------------ рефлексия

    private static Field staticField(String cls, String name) {
        return STATIC_FIELDS.computeIfAbsent(cls + "#" + name, k -> {
            try {
                Class<?> c = Class.forName(cls, false, AvatarGhostCleanup.class.getClassLoader());
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                fail("поле " + k, e);
                return null;
            }
        });
    }

    private static Object staticValue(String cls, String name) {
        try {
            Field f = staticField(cls, name);
            return f == null ? null : f.get(null);
        } catch (IllegalAccessException | RuntimeException e) {
            fail("чтение " + cls + "." + name, e);
            return null;
        }
    }

    private static Object invokeStatic(String cls, String method, Class<?>[] types, Object... args) throws ReflectiveOperationException {
        Class<?> c = Class.forName(cls, false, AvatarGhostCleanup.class.getClassLoader());
        Method m = c.getDeclaredMethod(method, types);
        m.setAccessible(true);
        return m.invoke(null, args);
    }

    private static Object fieldOf(Object target, String name) throws ReflectiveOperationException {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException ignored) {
                // выше по иерархии
            }
        }
        throw new NoSuchFieldException(name);
    }

    // ------------------------------------------------------------ владельцы

    /** Значение поля-владельца -> UUID: UUID, Optional&lt;UUID&gt;, любая сущность (Entity/LivingEntity/ServerPlayer). */
    private static UUID uuidOf(Object v) {
        if (v instanceof UUID u) {
            return u;
        }
        if (v instanceof Optional<?> o) {
            return o.map(AvatarGhostCleanup::uuidOf).orElse(null);
        }
        if (v instanceof Entity e) {
            return e.getUUID();
        }
        return null;
    }

    private static UUID ownerOf(Object element) {
        Field[] fields = OWNER_FIELDS.computeIfAbsent(element.getClass(), AvatarGhostCleanup::ownerFields);
        for (Field f : fields) {
            try {
                UUID u = uuidOf(f.get(element));
                if (u != null) {
                    return u;
                }
            } catch (IllegalAccessException ignored) {
                // следующее поле
            }
        }
        return null;
    }

    private static Field[] ownerFields(Class<?> type) {
        List<Field> found = new ArrayList<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                Class<?> t = f.getType();
                if (OWNER_NAMES.contains(f.getName()) && (t == UUID.class || t == Optional.class || Entity.class.isAssignableFrom(t))) {
                    try {
                        f.setAccessible(true);
                        found.add(f);
                    } catch (RuntimeException ignored) {
                        // пропускаем недоступное поле
                    }
                }
            }
        }
        return found.toArray(new Field[0]);
    }

    private static Field projectileOwnerField() {
        if (!projectileFieldTried) {
            projectileFieldTried = true;
            try {
                Field f = Projectile.class.getDeclaredField("ownerUUID");
                f.setAccessible(true);
                projectileOwnerUuid = f;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                projectileOwnerUuid = null;
            }
        }
        return projectileOwnerUuid;
    }

    /** Непосредственный владелец неживой сущности Avatar (null — не установлен/не снаряд и не из списка кастеров). */
    private static UUID immediateOwner(Entity entity) {
        if (entity instanceof Projectile projectile) {
            Entity owner = projectile.getOwner();
            if (owner != null) {
                return owner.getUUID();
            }
            Field f = projectileOwnerField();
            try {
                return f == null ? null : (UUID) f.get(projectile);
            } catch (IllegalAccessException | ClassCastException ignored) {
                return null;
            }
        }
        if (CASTER_ENTITY_CLASSES.contains(entity.getClass().getSimpleName())) {
            return ownerOf(entity);
        }
        return null;
    }

    /**
     * Корневой игрок-владелец по цепочке владельцев (снаряд -> сущность -> игрок): до 4 звеньев, повторы отбрасываются
     * (циклов нет). Возвращает UUID последнего известного звена, если дальше владельца нет или звено не загружено.
     */
    private static UUID rootOwner(ServerLevel level, UUID start) {
        UUID current = start;
        Set<UUID> seen = new HashSet<>();
        for (int hop = 0; hop < 4 && current != null && seen.add(current); hop++) {
            Entity e = level.getEntity(current);
            if (e == null || e instanceof ServerPlayer) {
                return current;
            }
            UUID next = immediateOwner(e);
            if (next == null) {
                return current;
            }
            current = next;
        }
        return current;
    }

    private static void neutralizeEntities(MinecraftServer server, UUID owner) {
        for (ServerLevel level : server.getAllLevels()) {
            List<Entity> doomed = new ArrayList<>();
            try {
                for (Entity entity : level.getAllEntities()) {
                    if (entity instanceof LivingEntity || !isAvatar(entity)) {
                        continue;
                    }
                    UUID immediate = immediateOwner(entity);
                    if (immediate != null && owner.equals(rootOwner(level, immediate))) {
                        doomed.add(entity);
                    }
                }
            } catch (RuntimeException e) {
                fail("поиск сущностей Avatar", e);
            }
            for (Entity entity : doomed) {
                entity.discard();
            }
        }
    }

    // ------------------------------------------------------------ сессия Avatar State

    private static void endAvatarState(ServerPlayer player) {
        try {
            if (staticValue(BASE + "avatar.AvatarState", "SESSIONS") instanceof Map<?, ?> sessions && sessions.containsKey(player.getUUID())) {
                invokeStatic(BASE + "avatar.AvatarState", "end", new Class<?>[]{ServerPlayer.class, boolean.class}, player, false);
            }
            invokeStatic(BASE + "avatar.AvatarRings", "dissolveAll", new Class<?>[]{ServerPlayer.class}, player);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail("Avatar State / кольца", e);
        }
    }

    // ------------------------------------------------------------ временные структуры и отложенные эффекты

    /**
     * Блоки Avatar хранит в {@code EarthWorks} (сохраняемая запись «оригинал/поставлено/время отката»; {@code revert}
     * сверяет текущее состояние блока и переносит откат для незагруженных чанков), поэтому мир восстанавливается нативно.
     * Здесь отключается ПОВЕДЕНИЕ структуры и, где есть нативный метод, откат запускается сразу: стена —
     * {@code Wall.lower()}; разлом — {@code EarthWorks.restore} по его блокам БЕЗ нативного «закрытия» (оно хоронит и ранит);
     * ров — {@code LavaMoat.cool(UUID)}; песчаная ловушка — {@code SinkingSands.close(Sink)}; огненная стена — сущности;
     * убежище/купол — запись (блоков нет); воздушная тюрьма — запись и эффект AIR_BOUND. Везде фильтр по UUID владельца.
     */
    private static void neutralizeStructures(MinecraftServer server, ServerPlayer player) {
        UUID id = player.getUUID();
        try {
            if (staticValue(BASE + "earth.EarthWall", "STANDING") instanceof Map<?, ?> walls) {
                Object list = walls.remove(id);
                if (list instanceof Collection<?> c) {
                    for (Object wall : new ArrayList<>(c)) {
                        Method lower = wall.getClass().getDeclaredMethod("lower");
                        lower.setAccessible(true);
                        lower.invoke(wall);
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail("стены земли", e);
        }
        try {
            if (staticValue(BASE + "earth.Earthquake", "FISSURES") instanceof Collection<?> fissures) {
                for (Object fissure : new ArrayList<>(fissures)) {
                    if (id.equals(ownerOf(fissure))) {
                        fissures.remove(fissure);
                        ServerLevel level = (ServerLevel) fieldOf(fissure, "world");
                        for (Object pos : (Collection<?>) fieldOf(fissure, "blocks")) {
                            invokeStatic(BASE + "earth.EarthWorks", "restore", new Class<?>[]{ServerLevel.class, BlockPos.class},
                                    level, pos);
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail("разломы земли", e);
        }
        try {
            if (staticValue(BASE + "lava.LavaMoat", "MOATS") instanceof Map<?, ?> moats && moats.containsKey(id)) {
                invokeStatic(BASE + "lava.LavaMoat", "cool", new Class<?>[]{UUID.class}, id);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail("лавовый ров", e);
        }
        try {
            if (staticValue(BASE + "sand.SinkingSands", "SINKS") instanceof Map<?, ?> sinks) {
                for (Object sink : new ArrayList<>(sinks.values())) {
                    if (id.equals(ownerOf(sink))) {
                        invokeStatic(BASE + "sand.SinkingSands", "close", new Class<?>[]{sink.getClass()}, sink);
                        sinks.values().remove(sink);
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail("зыбучие пески", e);
        }
        try {
            if (staticValue(BASE + "fire.WallOfFlames", "STANDING") instanceof Map<?, ?> flames) {
                Object list = flames.remove(id);
                if (list instanceof Collection<?> c) {
                    for (Object e : new ArrayList<>(c)) {
                        if (e instanceof Entity entity) {
                            entity.discard();
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            fail("стена пламени", e);
        }
        releasePrisons(server, id);
        purgeStorms();
    }

    /** Универсальная очистка по владельцу элемента для коллекций с {@code sweep = true} (см. таблицу зависимостей). */
    private static void sweepStaticEffects(UUID owner) {
        for (AvatarGhostDependencies.Coll coll : AvatarGhostDependencies.COLLECTIONS) {
            if (!coll.sweep()) {
                continue;
            }
            Object value = staticValue(coll.cls(), coll.field());
            try {
                if (value instanceof Map<?, ?> map) {
                    map.values().removeIf(v -> v != null && owner.equals(ownerOf(v)));
                } else if (value instanceof Collection<?> collection) {
                    collection.removeIf(v -> v != null && owner.equals(ownerOf(v)));
                }
            } catch (RuntimeException e) {
                fail("очистка " + coll.cls() + "." + coll.field(), e);
            }
        }
    }

    private static void releasePrisons(MinecraftServer server, UUID owner) {
        try {
            Object prisons = staticValue(BASE + "avatar.AirSphere", "PRISONS");
            List<UUID> victims = ownedKeys(IMPRISONED, owner);
            if (victims.isEmpty() || !(prisons instanceof Map<?, ?> map)) {
                return;
            }
            for (UUID victim : victims) {
                map.remove(victim);
                IMPRISONED.remove(victim);
            }
        } catch (RuntimeException | LinkageError e) {
            fail("воздушная тюрьма", e);
        }
    }

    private static <K> List<K> ownedKeys(Map<K, UUID> map, UUID owner) {
        List<K> keys = new ArrayList<>();
        synchronized (map) {
            for (Map.Entry<K, UUID> e : map.entrySet()) {
                if (owner.equals(e.getValue())) {
                    keys.add(e.getKey());
                }
            }
        }
        return keys;
    }

    // ------------------------------------------------------------ захоронения

    static void recordBury(UUID victim, UUID owner) {
        try {
            if (staticValue(BASE + "earth.Burials", "BURIED") instanceof Map<?, ?> buried && buried.containsKey(victim)) {
                BURIED_BY.put(victim, owner);
            }
        } catch (RuntimeException e) {
            fail("запись владельца захоронения", e);
        }
    }

    /**
     * Освобождает захоронения призрака нативным {@code Burials.smashFree(level, victim)} (снимает «землю» вокруг жертвы через
     * {@code EarthWorks.borrow}, блоки откатываются сами по записи EarthWorks; урона нет). Только жертвы, чьё захоронение
     * создано из действия призрака (владелец записан). Записи без владельца (тики Earthquake/IceFissure/SinkingSands.pack)
     * не трогаются — см. handoff.
     */
    private static void releaseBurials(MinecraftServer server, UUID owner) {
        try {
            if (!(staticValue(BASE + "earth.Burials", "BURIED") instanceof Map<?, ?> buried)) {
                return;
            }
            for (UUID victim : ownedKeys(BURIED_BY, owner)) {
                if (!buried.containsKey(victim)) {
                    BURIED_BY.remove(victim);
                    continue;
                }
                for (ServerLevel level : server.getAllLevels()) {
                    if (level.getEntity(victim) instanceof LivingEntity living) {
                        invokeStatic(BASE + "earth.Burials", "smashFree", new Class<?>[]{ServerLevel.class, LivingEntity.class},
                                level, living);
                        BURIED_BY.remove(victim);
                        break;
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail("захоронения", e);
        }
    }

    // ------------------------------------------------------------ статус-эффекты

    static void recordImprison(UUID victim, UUID owner) {
        IMPRISONED.put(victim, owner);
    }

    /**
     * Запоминает наложившего эффект avatarmod: источник события (если задан) либо игрок из области действия
     * ({@code tryStart/tickAction}). Повторное наложение без атрибуции (обновление из тика структуры) сохраняет прежнего
     * владельца; без записи и без атрибуции владелец не угадывается.
     */
    static void recordEffect(LivingEntity victim, Holder<MobEffect> effect, UUID owner) {
        if (owner == null || victim == null) {
            return;
        }
        effect.unwrapKey().ifPresent(key -> {
            if (NAMESPACE.equals(key.location().getNamespace())) {
                EFFECT_BY.put(new EffectKey(victim.getUUID(), key.location()), owner);
            }
        });
    }

    static void forgetEffect(LivingEntity victim, Holder<MobEffect> effect) {
        effect.unwrapKey().ifPresent(key -> EFFECT_BY.remove(new EffectKey(victim.getUUID(), key.location())));
    }

    /** Снимает ТОЛЬКО записанные эффекты avatarmod, наложенные этим игроком; прочие эффекты и чужие записи не затрагиваются. */
    private static void releaseEffects(MinecraftServer server, UUID owner) {
        for (EffectKey key : ownedKeys(EFFECT_BY, owner)) {
            Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.getHolder(key.effect()).map(h -> (Holder<MobEffect>) h).orElse(null);
            if (holder == null) {
                EFFECT_BY.remove(key);
                continue;
            }
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(key.victim()) instanceof LivingEntity living) {
                    living.removeEffect(holder);
                    EFFECT_BY.remove(key);
                    break;
                }
            }
        }
    }

    static boolean effectRegistryPresent() {
        return BuiltInRegistries.MOB_EFFECT.containsKey(ResourceLocation.fromNamespaceAndPath(NAMESPACE, "air_bound"));
    }

    // ------------------------------------------------------------ молнии

    /** Запоминает владельца только что добавленной записи {@code StormStrikes.PENDING} (последний элемент). */
    static void recordStorm(UUID owner) {
        try {
            if (staticValue(BASE + "lightning.StormStrikes", "PENDING") instanceof List<?> list && !list.isEmpty()) {
                STORMS.put(list.get(list.size() - 1), owner == null ? AvatarGhostGate.CONSOLE : owner);
            }
        } catch (RuntimeException e) {
            fail("запись владельца молнии", e);
        }
    }

    /**
     * Исполнение-время (из {@code StormStrikes.tick} ДО исполнения и при переходе): удаляются записи, чей владелец призрак ИЛИ
     * не установлен/не определён (fail-closed). Консольные и живые владельцы не затрагиваются.
     */
    static void purgeStorms() {
        try {
            if (!(staticValue(BASE + "lightning.StormStrikes", "PENDING") instanceof List<?> list)) {
                return;
            }
            synchronized (STORMS) {
                list.removeIf(e -> AvatarGhostGate.blocksOwner(STORMS.get(e)));
            }
        } catch (RuntimeException e) {
            fail("очистка молний", e);
        }
    }

    // ------------------------------------------------------------ отказы

    private static void fail(String what, Throwable error) {
        boolean structural = error instanceof LinkageError || error instanceof ClassCastException
                || error instanceof SecurityException || error instanceof java.lang.reflect.InaccessibleObjectException
                || (error instanceof ReflectiveOperationException && !(error instanceof InvocationTargetException));
        if (structural) {
            AvatarGhostGate.reportIncompatible(what, error);
            return;
        }
        Throwable cause = error instanceof InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : error;
        long now = System.currentTimeMillis();
        if (now - lastWarn > 60_000L) {
            lastWarn = now;
            ExampleMod.LOGGER.error("Root Impact: очистка последствий Avatar у призрака — {} не выполнена (повтор при следующей "
                    + "очистке): {}", what, cause.toString());
        }
    }
}
