package com.example.examplemod.rootimpact.scars;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;

/**
 * Pixel editor for the full 64x64 Minecraft skin UV atlas.
 * A live 3D player preview is rendered beside the atlas; painting the atlas updates that preview instantly.
 */
public final class ScarEditorScreen extends Screen {
    private static final int[] PALETTE = {
            0xFFD52B3E, 0xFF8F1D2C, 0xFF6D2D91, 0xFF202020,
            0xFF7B3F24, 0xFFB36B43, 0xFFE0B6A1, 0xFF4F719A
    };

    private final Screen parent;
    private EditBox nickname;
    private EditBox hexColor;
    private RemotePlayer previewPlayer;
    private byte[] pixels = new byte[ScarData.PIXEL_BYTES];
    private String targetName = "";
    private String status = "Введите ник игрока и нажмите «Загрузить».";
    private int selectedColor = PALETTE[0];
    private boolean painting;
    private int canvasX;
    private int canvasY;
    private int canvasScale;

    public ScarEditorScreen(Screen parent) {
        super(Component.literal("Редактор шрамов"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = 22;
        this.nickname = this.addRenderableWidget(new EditBox(this.font, left, 36, 150, 20, Component.literal("Ник игрока")));
        this.nickname.setMaxLength(16);
        this.addRenderableWidget(Button.builder(Component.literal("Загрузить"), button -> loadTarget())
                .bounds(left + 158, 36, 76, 20).build());

        this.hexColor = this.addRenderableWidget(new EditBox(this.font, left, 340, 76, 20, Component.literal("HEX")));
        this.hexColor.setMaxLength(6);
        this.hexColor.setValue(String.format("%06X", selectedColor & 0xFFFFFF));
        this.addRenderableWidget(Button.builder(Component.literal("Цвет"), button -> applyHexColor())
                .bounds(left + 82, 340, 58, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Сохранить"), button -> saveAtlas())
                .bounds(left, this.height - 34, 82, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Очистить"), button -> clearAtlas())
                .bounds(left + 88, this.height - 34, 82, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                .bounds(left + 176, this.height - 34, 82, 20).build());

        this.canvasScale = Math.max(2, Math.min(3, (this.height - 138) / 64));
        int size = 64 * this.canvasScale;
        this.canvasX = this.width - size - 28;
        this.canvasY = 78;
    }

    private void loadTarget() {
        String name = this.nickname.getValue().trim();
        if (!ScarData.validName(name)) {
            this.status = "Ник должен содержать 3–16 латинских букв, цифр или _.";
            return;
        }

        this.targetName = name;
        this.pixels = new byte[ScarData.PIXEL_BYTES];
        ScarClientData.update(name, this.pixels);
        resolvePreview(name);
        this.status = "Запрашиваю сохранённые шрамы для " + name + "...";
        PacketDistributor.sendToServer(new ScarRequestPayload(name));
    }

    private void resolvePreview(String name) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.getConnection() == null) {
            this.previewPlayer = null;
            this.status = "Редактор шрамов доступен только в подключённом мире.";
            return;
        }

        PlayerInfo info = minecraft.getConnection().getPlayerInfo(name);
        GameProfile profile;
        if (info != null) {
            profile = info.getProfile();
            this.status = "Скин загружен из текущего игрового соединения: " + profile.getName() + ".";
        } else {
            UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
            profile = new GameProfile(offlineId, name);
            this.status = "Игрок не в сети: предпросмотр использует базовую модель. Шрамы сохранятся по нику и применятся при входе.";
        }
        this.previewPlayer = new RemotePlayer(minecraft.level, profile);
        this.previewPlayer.setPos(0.0, 0.0, 0.0);
    }

    public void receiveAtlas(String playerName, byte[] atlas) {
        if (!this.targetName.equalsIgnoreCase(playerName) || atlas.length != ScarData.PIXEL_BYTES) return;
        this.targetName = playerName;
        this.nickname.setValue(playerName);
        this.pixels = Arrays.copyOf(atlas, atlas.length);
        ScarClientData.update(playerName, this.pixels);
        this.status = "Данные загружены: " + playerName + ". Рисуйте по UV-карте — 3D-предпросмотр обновляется сразу.";
    }

    private void saveAtlas() {
        if (!ScarData.validName(this.targetName)) {
            this.status = "Сначала загрузите ник игрока.";
            return;
        }
        PacketDistributor.sendToServer(new ScarSavePayload(this.targetName, Arrays.copyOf(this.pixels, this.pixels.length)));
        this.status = "Отправляю шрамы на сервер...";
    }

    private void clearAtlas() {
        Arrays.fill(this.pixels, (byte) 0);
        ScarClientData.update(this.targetName, this.pixels);
        this.status = "Все шрамы удалены из редактора. Нажмите «Сохранить», чтобы применить.";
    }

    private void applyHexColor() {
        String hex = this.hexColor.getValue().replace("#", "").trim();
        if (!hex.matches("[0-9A-Fa-f]{6}")) {
            this.status = "Цвет должен быть задан шестью HEX-символами, например C52D3C.";
            return;
        }
        this.selectedColor = 0xDC000000 | Integer.parseInt(hex, 16);
        this.status = "Выбран цвет #" + hex.toUpperCase(java.util.Locale.ROOT) + ".";
    }

    private void paint(double mouseX, double mouseY, boolean erase) {
        if (mouseX < this.canvasX || mouseY < this.canvasY
                || mouseX >= this.canvasX + 64 * this.canvasScale
                || mouseY >= this.canvasY + 64 * this.canvasScale) return;

        int x = (int) ((mouseX - this.canvasX) / this.canvasScale);
        int y = (int) ((mouseY - this.canvasY) / this.canvasScale);
        int offset = (y * 64 + x) * ScarData.BYTES_PER_PIXEL;
        if (erase) {
            Arrays.fill(this.pixels, offset, offset + ScarData.BYTES_PER_PIXEL, (byte) 0);
        } else {
            this.pixels[offset] = (byte) ((this.selectedColor >> 16) & 0xFF);
            this.pixels[offset + 1] = (byte) ((this.selectedColor >> 8) & 0xFF);
            this.pixels[offset + 2] = (byte) (this.selectedColor & 0xFF);
            this.pixels[offset + 3] = (byte) ((this.selectedColor >> 24) & 0xFF);
        }
        ScarClientData.update(this.targetName, this.pixels);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int swatchX = 22;
        int swatchY = 374;
        for (int i = 0; i < PALETTE.length; i++) {
            int x = swatchX + i * 24;
            if (mouseX >= x && mouseX < x + 18 && mouseY >= swatchY && mouseY < swatchY + 18) {
                this.selectedColor = PALETTE[i];
                this.hexColor.setValue(String.format("%06X", this.selectedColor & 0xFFFFFF));
                return true;
            }
        }

        if (button == 0 || button == 1) {
            if (mouseX >= this.canvasX && mouseX < this.canvasX + 64 * this.canvasScale
                    && mouseY >= this.canvasY && mouseY < this.canvasY + 64 * this.canvasScale) {
                this.painting = true;
                paint(mouseX, mouseY, button == 1);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.painting) {
            paint(mouseX, mouseY, button == 1);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.painting = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(this.parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xE0101118);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);
        graphics.drawString(this.font, "Ник игрока", 22, 23, 0xC8C8C8, false);
        graphics.drawString(this.font, "3D-предпросмотр", 40, 67, 0xFFFFFF, false);
        graphics.fill(28, 86, 244, Math.min(this.height - 55, 330), 0x55303038);

        if (this.previewPlayer != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    graphics, 35, 83, 238, Math.min(this.height - 52, 330),
                    92, 0.0F, mouseX, mouseY, this.previewPlayer
            );
        } else {
            graphics.drawCenteredString(this.font, "Нет модели игрока", 136, 190, 0xA0A0A0);
        }

        graphics.drawString(this.font, "Палитра", 22, 362, 0xC8C8C8, false);
        for (int i = 0; i < PALETTE.length; i++) {
            int x = 22 + i * 24;
            int color = PALETTE[i];
            graphics.fill(x, 374, x + 18, 392, color);
            if (color == this.selectedColor) {
                graphics.fill(x - 1, 373, x + 19, 374, 0xFFFFFFFF);
                graphics.fill(x - 1, 392, x + 19, 393, 0xFFFFFFFF);
                graphics.fill(x - 1, 373, x, 393, 0xFFFFFFFF);
                graphics.fill(x + 18, 373, x + 19, 393, 0xFFFFFFFF);
            }
        }

        graphics.drawString(this.font, "UV-карта кожи 64×64", this.canvasX, 58, 0xFFFFFF, false);
        int atlasSize = 64 * this.canvasScale;
        if (this.previewPlayer != null) {
            ResourceLocation skin = this.previewPlayer.getSkin().texture();
            graphics.blit(skin, this.canvasX, this.canvasY, 0.0F, 0.0F, atlasSize, atlasSize, 64, 64);
        } else {
            graphics.fill(this.canvasX, this.canvasY, this.canvasX + atlasSize, this.canvasY + atlasSize, 0xFF303038);
        }

        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int offset = (y * 64 + x) * ScarData.BYTES_PER_PIXEL;
                int alpha = this.pixels[offset + 3] & 0xFF;
                if (alpha == 0) continue;
                int red = this.pixels[offset] & 0xFF;
                int green = this.pixels[offset + 1] & 0xFF;
                int blue = this.pixels[offset + 2] & 0xFF;
                int color = alpha << 24 | red << 16 | green << 8 | blue;
                int x1 = this.canvasX + x * this.canvasScale;
                int y1 = this.canvasY + y * this.canvasScale;
                graphics.fill(x1, y1, x1 + this.canvasScale, y1 + this.canvasScale, color);
            }
        }

        for (int i = 0; i <= 64; i += 8) {
            int offset = i * this.canvasScale;
            graphics.fill(this.canvasX + offset, this.canvasY, this.canvasX + offset + 1, this.canvasY + atlasSize, 0x55303030);
            graphics.fill(this.canvasX, this.canvasY + offset, this.canvasX + atlasSize, this.canvasY + offset + 1, 0x55303030);
        }
        graphics.fill(this.canvasX - 1, this.canvasY - 1, this.canvasX + atlasSize + 1, this.canvasY, 0xFFFFFFFF);
        graphics.fill(this.canvasX - 1, this.canvasY + atlasSize, this.canvasX + atlasSize + 1, this.canvasY + atlasSize + 1, 0xFFFFFFFF);
        graphics.fill(this.canvasX - 1, this.canvasY - 1, this.canvasX, this.canvasY + atlasSize + 1, 0xFFFFFFFF);
        graphics.fill(this.canvasX + atlasSize, this.canvasY - 1, this.canvasX + atlasSize + 1, this.canvasY + atlasSize + 1, 0xFFFFFFFF);

        graphics.drawString(this.font, "ЛКМ — рисовать; ПКМ — стирать. UV-карта точно соответствует частям модели.", this.canvasX, this.canvasY + atlasSize + 8, 0xC8C8C8, false);
        graphics.drawString(this.font, this.status, 22, this.height - 54, 0xE0E0E0, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
