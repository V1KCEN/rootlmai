package com.example.examplemod.client.keys;

import com.example.examplemod.ExampleMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Два независимых профиля клавиш.
 * <p>
 * <b>Принцип.</b> Профиль 1 — обычные (стандартные) привязки игрока, профиль 2 — альтернативные. Оба профиля хранятся
 * в {@code config/examplemod-key-profiles.json} ({@code привязка = "МОДИФИКАТОР:имя_клавиши"} для каждого
 * {@link KeyMapping} по его внутреннему имени — это охватывает ванильные клавиши и клавиши других модов).
 * В игре всегда применён ТОЛЬКО активный профиль (его клавиши записаны в {@link KeyMapping}), поэтому привязки
 * неактивного профиля сработать не могут. Ванильный экран «Управление» всегда редактирует активный профиль:
 * при его закрытии изменения запоминаются в активном профиле. Клавиша переключения профилей
 * ({@link #SWITCH_KEY}) в профили не входит и одинакова в обоих.
 * <p>
 * <b>Переключение.</b> Перед сменой профиля текущие клавиши запоминаются в активном профиле, затем применяется
 * целевой профиль, пересобирается таблица клавиш ({@link KeyMapping#resetMapping()}) и все клавиши «отпускаются»
 * ({@link KeyMapping#releaseAll()}), чтобы зажатая клавиша или накопленные нажатия не вызвали действие.
 */
@EventBusSubscriber(modid = ExampleMod.MODID, value = Dist.CLIENT)
public final class KeyProfiles {

    public static final int PROFILE_COUNT = 2;

    /** Клавиша переключения профилей (одинакова в обоих профилях, переназначается как обычная клавиша). */
    public static final KeyMapping SWITCH_KEY = new KeyMapping(
            "key.examplemod.switch_profile", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, "key.categories.examplemod");

    /** Данные профилей (сохраняются в JSON). */
    private static final class Data {
        int active = 0;
        List<Map<String, String>> profiles = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data data;

    private KeyProfiles() {
    }

    // ------------------------------------------------------------------
    // События
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(SWITCH_KEY);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) return;
        ensureLoaded(mc);

        while (SWITCH_KEY.consumeClick()) {
            if (mc.screen == null) { // в меню переключение игнорируем
                switchTo((active() + 1) % PROFILE_COUNT);
            }
        }
    }

    /**
     * Ванильный экран привязок клавиш. Определяется по имени класса, а не по типу: пакет экрана менялся между версиями
     * Minecraft (screens.controls -> screens.options.controls), и прямой импорт не гарантирует компиляцию.
     */
    private static boolean isControlsScreen(Screen screen) {
        return screen != null && screen.getClass().getSimpleName().equals("KeyBindsScreen");
    }

    /** Кнопка в ванильном экране «Управление» + запоминание изменений при его закрытии. */
    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (isControlsScreen(event.getScreen())) {
            Screen screen = event.getScreen();
            event.addListener(Button.builder(Component.literal("Профили клавиш"),
                            button -> Minecraft.getInstance().setScreen(new KeyProfilesScreen(screen)))
                    .bounds(8, 6, 110, 20).build());
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (isControlsScreen(event.getScreen())) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options != null) {
                ensureLoaded(mc);
                snapshotActive(mc);
            }
        }
    }

    // ------------------------------------------------------------------
    // Загрузка/сохранение
    // ------------------------------------------------------------------

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("examplemod-key-profiles.json");
    }

    private static void ensureLoaded(Minecraft mc) {
        if (data != null) return;

        Data loaded = null;
        Path path = file();
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                loaded = GSON.fromJson(reader, Data.class);
            } catch (IOException | RuntimeException e) {
                ExampleMod.LOGGER.warn("Root Impact: не удалось прочитать профили клавиш, будут созданы заново", e);
            }
        }
        if (loaded == null || loaded.profiles == null || loaded.profiles.size() != PROFILE_COUNT) {
            loaded = new Data();
            Map<String, String> standard = snapshotLive(mc);
            loaded.profiles.add(standard);                       // профиль 1: текущие (стандартные) привязки
            loaded.profiles.add(new LinkedHashMap<>(standard));  // профиль 2: стартует как копия, дальше меняется независимо
        }
        data = loaded;
        data.active = Math.max(0, Math.min(PROFILE_COUNT - 1, data.active));

        // JSON авторитетен: применяем активный профиль (options.txt мог быть сохранён в другом состоянии)
        applyToMappings(mc, data.profiles.get(data.active));
        save();
    }

    private static void save() {
        if (data == null) return;
        try (Writer writer = Files.newBufferedWriter(file())) {
            GSON.toJson(data, writer);
        } catch (IOException e) {
            ExampleMod.LOGGER.warn("Root Impact: не удалось сохранить профили клавиш", e);
        }
    }

    // ------------------------------------------------------------------
    // Привязки
    // ------------------------------------------------------------------

    public static String encode(KeyModifier modifier, InputConstants.Key key) {
        return modifier.name() + ":" + key.getName();
    }

    public static KeyModifier decodeModifier(String binding) {
        int split = binding.indexOf(':');
        return KeyModifier.valueFromString(split < 0 ? "NONE" : binding.substring(0, split));
    }

    public static InputConstants.Key decodeKey(String binding) {
        int split = binding.indexOf(':');
        String name = split < 0 ? binding : binding.substring(split + 1);
        try {
            return InputConstants.getKey(name);
        } catch (IllegalArgumentException e) {
            return InputConstants.UNKNOWN;
        }
    }

    /** Все привязки, входящие в профили: каждая клавиша, кроме самой клавиши переключения. */
    public static List<KeyMapping> mappings(Minecraft mc) {
        List<KeyMapping> result = new ArrayList<>();
        for (KeyMapping mapping : mc.options.keyMappings) {
            if (mapping != SWITCH_KEY) result.add(mapping);
        }
        return result;
    }

    private static Map<String, String> snapshotLive(Minecraft mc) {
        Map<String, String> map = new LinkedHashMap<>();
        for (KeyMapping mapping : mappings(mc)) {
            map.put(mapping.getName(), encode(mapping.getKeyModifier(), mapping.getKey()));
        }
        return map;
    }

    private static void snapshotActive(Minecraft mc) {
        data.profiles.set(data.active, snapshotLive(mc));
        save();
    }

    private static void applyToMappings(Minecraft mc, Map<String, String> profile) {
        for (KeyMapping mapping : mappings(mc)) {
            String binding = profile.get(mapping.getName());
            if (binding == null) continue; // привязка, которой нет в профиле (новый мод), остаётся как есть
            mapping.setKeyModifierAndCode(decodeModifier(binding), decodeKey(binding));
        }
        KeyMapping.resetMapping();
    }

    // ------------------------------------------------------------------
    // API для экрана и переключения
    // ------------------------------------------------------------------

    public static int active() {
        return data == null ? 0 : data.active;
    }

    /** Привязка профиля (если профиль ещё не знает клавишу — текущая живая привязка). */
    public static String binding(Minecraft mc, int profile, KeyMapping mapping) {
        ensureLoaded(mc);
        String binding = data.profiles.get(profile).get(mapping.getName());
        return binding != null ? binding : encode(mapping.getKeyModifier(), mapping.getKey());
    }

    /** Меняет привязку в профиле; если профиль активен — сразу и в игре. */
    public static void setBinding(Minecraft mc, int profile, KeyMapping mapping, KeyModifier modifier, InputConstants.Key key) {
        ensureLoaded(mc);
        String binding = encode(modifier, key);
        data.profiles.get(profile).put(mapping.getName(), binding);
        if (profile == data.active) {
            mapping.setKeyModifierAndCode(modifier, key);
            KeyMapping.resetMapping();
            mc.options.save();
        }
        save();
    }

    /** Сбрасывает профиль к стандартным клавишам игры (клавиши по умолчанию, без модификаторов). */
    public static void resetProfile(Minecraft mc, int profile) {
        ensureLoaded(mc);
        Map<String, String> defaults = new LinkedHashMap<>();
        for (KeyMapping mapping : mappings(mc)) {
            defaults.put(mapping.getName(), encode(KeyModifier.NONE, mapping.getDefaultKey()));
        }
        data.profiles.set(profile, defaults);
        if (profile == data.active) {
            applyToMappings(mc, defaults);
            KeyMapping.releaseAll();
            mc.options.save();
        }
        save();
    }

    /** Переключает активный профиль, не вызывая случайных действий. */
    public static void switchTo(int profile) {
        Minecraft mc = Minecraft.getInstance();
        ensureLoaded(mc);
        if (profile == data.active || profile < 0 || profile >= PROFILE_COUNT) return;

        snapshotActive(mc);                       // запоминаем правки ванильного экрана «Управление»
        data.active = profile;
        applyToMappings(mc, data.profiles.get(profile));
        KeyMapping.releaseAll();                  // зажатые клавиши и накопленные нажатия не должны сработать
        mc.options.save();
        save();

        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal(
                    "Профиль клавиш: " + (profile + 1) + (profile == 0 ? " (стандартный)" : " (альтернативный)")), true);
        }
    }

    /** Список клавиш, конфликтующих с данной в профиле (та же клавиша и модификатор, пересекающиеся контексты). */
    public static List<KeyMapping> conflicts(Minecraft mc, int profile, KeyMapping mapping) {
        List<KeyMapping> result = new ArrayList<>();
        String own = binding(mc, profile, mapping);
        if (decodeKey(own).equals(InputConstants.UNKNOWN)) return result;

        for (KeyMapping other : mappings(mc)) {
            if (other == mapping) continue;
            String theirs = binding(mc, profile, other);
            if (own.equals(theirs)
                    && mapping.getKeyConflictContext().conflicts(other.getKeyConflictContext())) {
                result.add(other);
            }
        }
        return result;
    }
}
