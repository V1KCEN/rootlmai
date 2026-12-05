package com.example.examplemod.client.keys;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Экран профилей клавиш: выбор редактируемого профиля, список привязок выбранного профиля с индикацией конфликтов,
 * переназначение клавиш (клик по кнопке, затем нужная клавиша/кнопка мыши; Esc — снять привязку),
 * сброс профиля, кнопка «Сделать активным» и назначение клавиши переключения профилей.
 */
public class KeyProfilesScreen extends Screen {

    private static final int ROW_HEIGHT = 22;

    private final Screen parent;
    private int editing;                       // редактируемый профиль (0/1)
    private KeyList list;
    private Button profileOneButton;
    private Button profileTwoButton;
    private Button activateButton;
    private Button switchKeyButton;

    /** Кого сейчас «слушаем» для переназначения (null — никого). */
    private KeyMapping listening;
    private boolean listeningSwitchKey;

    public KeyProfilesScreen(Screen parent) {
        super(Component.literal("Профили клавиш"));
        this.parent = parent;
        this.editing = KeyProfiles.active();
    }

    @Override
    protected void init() {
        int center = this.width / 2;

        this.profileOneButton = this.addRenderableWidget(Button.builder(Component.empty(), b -> select(0))
                .bounds(center - 155, 28, 100, 20).build());
        this.profileTwoButton = this.addRenderableWidget(Button.builder(Component.empty(), b -> select(1))
                .bounds(center - 50, 28, 100, 20).build());
        this.activateButton = this.addRenderableWidget(Button.builder(Component.literal("Сделать активным"),
                        b -> KeyProfiles.switchTo(this.editing))
                .bounds(center + 55, 28, 100, 20).build());

        this.list = new KeyList(this.minecraft, this.width, this.height - 100, 54, ROW_HEIGHT);
        this.addRenderableWidget(this.list);

        this.addRenderableWidget(Button.builder(Component.literal("Сбросить профиль"), b -> {
                    KeyProfiles.resetProfile(this.minecraft, this.editing);
                    this.list.refresh();
                }).bounds(center - 155, this.height - 40, 100, 20).build());
        this.switchKeyButton = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
                    this.listening = null;
                    this.listeningSwitchKey = true;
                    updateButtons();
                }).bounds(center - 50, this.height - 40, 100, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(center + 55, this.height - 40, 100, 20).build());

        this.list.refresh();
        updateButtons();
    }

    private void select(int profile) {
        this.editing = profile;
        this.listening = null;
        this.listeningSwitchKey = false;
        this.list.refresh();
        updateButtons();
    }

    private void updateButtons() {
        int active = KeyProfiles.active();
        this.profileOneButton.setMessage(profileLabel(0, active));
        this.profileTwoButton.setMessage(profileLabel(1, active));
        this.activateButton.active = this.editing != active;

        MutableComponent key = KeyProfiles.SWITCH_KEY.getTranslatedKeyMessage().copy();
        this.switchKeyButton.setMessage(this.listeningSwitchKey
                ? Component.literal("> ").append(key.withStyle(ChatFormatting.YELLOW)).append(" <")
                : Component.literal("Переключение: ").append(key));
    }

    private Component profileLabel(int profile, int active) {
        String name = (profile == 0 ? "Профиль 1" : "Профиль 2") + (profile == active ? " \u25CF" : "");
        MutableComponent label = Component.literal(name);
        if (profile == this.editing) label.withStyle(ChatFormatting.UNDERLINE);
        if (profile == active) label.withStyle(ChatFormatting.GREEN);
        return label;
    }

    // ------------------------------------------------------------------
    // Ввод для переназначения
    // ------------------------------------------------------------------

    private void assign(InputConstants.Key key, KeyModifier modifier) {
        if (this.listeningSwitchKey) {
            KeyProfiles.SWITCH_KEY.setKey(key);
            KeyMapping.resetMapping();
            this.minecraft.options.save();
            this.listeningSwitchKey = false;
        } else if (this.listening != null) {
            KeyProfiles.setBinding(this.minecraft, this.editing, this.listening, modifier, key);
            this.listening = null;
        }
        this.list.refresh();
        updateButtons();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.listening != null || this.listeningSwitchKey) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                assign(InputConstants.UNKNOWN, KeyModifier.NONE);   // Esc снимает привязку
            } else if (isModifierKey(keyCode)) {
                return true;                                         // чистый модификатор — ждём основную клавишу
            } else {
                assign(InputConstants.getKey(keyCode, scanCode),
                        this.listeningSwitchKey ? KeyModifier.NONE : KeyModifier.getActiveModifier());
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static boolean isModifierKey(int keyCode) {
        return keyCode == GLFW.GLFW_KEY_LEFT_SHIFT || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
                || keyCode == GLFW.GLFW_KEY_LEFT_CONTROL || keyCode == GLFW.GLFW_KEY_RIGHT_CONTROL
                || keyCode == GLFW.GLFW_KEY_LEFT_ALT || keyCode == GLFW.GLFW_KEY_RIGHT_ALT;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((this.listening != null || this.listeningSwitchKey) && button >= 0) {
            // Во время ожидания клик назначается как кнопка мыши (кроме клика по самой кнопке ожидания — он идёт через её обработчик)
            boolean overOwnButton = this.list.isMouseOverActiveButton(mouseX, mouseY) || this.switchKeyButton.isMouseOver(mouseX, mouseY);
            if (!overOwnButton) {
                assign(InputConstants.Type.MOUSE.getOrCreate(button),
                        this.listeningSwitchKey ? KeyModifier.NONE : KeyModifier.getActiveModifier());
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xFFFFFF);
        Component state = Component.literal("Активен: профиль " + (KeyProfiles.active() + 1)
                + " | Редактируется: профиль " + (this.editing + 1));
        graphics.drawCenteredString(this.font, state, this.width / 2, this.height - 62, 0xA0A0A0);
    }

    // ------------------------------------------------------------------
    // Список привязок
    // ------------------------------------------------------------------

    private final class KeyList extends ContainerObjectSelectionList<KeyList.Row> {

        KeyList(Minecraft mc, int width, int height, int y, int itemHeight) {
            super(mc, width, height, y, itemHeight);
        }

        void refresh() {
            this.clearEntries();
            List<KeyMapping> mappings = KeyProfiles.mappings(this.minecraft).stream()
                    .sorted(Comparator.comparing(KeyMapping::getCategory).thenComparing(KeyMapping::getName))
                    .collect(Collectors.toList());
            for (KeyMapping mapping : mappings) {
                this.addEntry(new Row(mapping));
            }
        }

        boolean isMouseOverActiveButton(double mouseX, double mouseY) {
            for (Row row : this.children()) {
                if (row.mapping == KeyProfilesScreen.this.listening && row.button.isMouseOver(mouseX, mouseY)) return true;
            }
            return false;
        }

        @Override
        public int getRowWidth() {
            return 320;
        }

        @Override
        protected int getScrollbarPosition() {
            return this.width / 2 + 170;
        }

        private final class Row extends ContainerObjectSelectionList.Entry<Row> {
            private final KeyMapping mapping;
            private final Button button;

            Row(KeyMapping mapping) {
                this.mapping = mapping;
                this.button = Button.builder(Component.empty(), b -> {
                    KeyProfilesScreen.this.listeningSwitchKey = false;
                    KeyProfilesScreen.this.listening = this.mapping;
                    KeyProfilesScreen.this.updateButtons();
                    KeyList.this.refresh();
                }).bounds(0, 0, 100, 20).build();
            }

            @Override
            public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
                               int mouseX, int mouseY, boolean hovering, float partialTick) {
                Minecraft mc = KeyProfilesScreen.this.minecraft;
                int profile = KeyProfilesScreen.this.editing;
                String binding = KeyProfiles.binding(mc, profile, this.mapping);
                List<KeyMapping> conflicts = KeyProfiles.conflicts(mc, profile, this.mapping);
                boolean waiting = this.mapping == KeyProfilesScreen.this.listening;

                MutableComponent keyText = KeyProfiles.decodeModifier(binding).getCombinedName(
                        KeyProfiles.decodeKey(binding), () -> KeyProfiles.decodeKey(binding).getDisplayName()).copy();
                if (waiting) {
                    keyText = Component.literal("> ").append(keyText.withStyle(ChatFormatting.YELLOW)).append(" <");
                } else if (!conflicts.isEmpty()) {
                    keyText = Component.literal("[ ").append(keyText).append(" ]").withStyle(ChatFormatting.RED);
                }
                this.button.setMessage(keyText);
                this.button.setX(left + width - 100);
                this.button.setY(top);
                this.button.setTooltip(conflicts.isEmpty() ? null : Tooltip.create(Component.literal("Конфликт: ")
                        .append(Component.literal(conflicts.stream()
                                .map(m -> Component.translatable(m.getName()).getString())
                                .collect(Collectors.joining(", "))))));
                this.button.render(graphics, mouseX, mouseY, partialTick);

                Component name = Component.translatable(this.mapping.getName());
                graphics.drawString(mc.font, name, left, top + 6, conflicts.isEmpty() ? 0xFFFFFF : 0xFF5555, false);
            }

            @Override
            public List<? extends GuiEventListener> children() {
                return List.of(this.button);
            }

            @Override
            public List<? extends NarratableEntry> narratables() {
                return List.<NarratableEntry>of(this.button);
            }
        }
    }
}
