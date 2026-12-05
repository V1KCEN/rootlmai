package com.example.examplemod.rootimpact.lives;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * HUD Limited Lives:
 * <ul>
 *   <li>тонкая полоса жизней сразу под полоской опыта (между ней и хотбаром), заполняется как жизни/максимум;</li>
 *   <li>для призрака над цифрой уровня опыта — оставшееся время до возрождения, значение обновляется
 *       раз в 10 минут (30 -> 20 -> 10 мин).</li>
 * </ul>
 */
@EventBusSubscriber(modid = "examplemod", value = Dist.CLIENT)
public final class LivesHud {

    private static final int BAR_WIDTH = 182;       // ширина полоски опыта
    private static final int BAR_HEIGHT = 2;        // зазор между полоской опыта и хотбаром
    private static final int COLOR_BACK = 0xFF2A0A0A;
    private static final int COLOR_FILL = 0xFFC03030;
    private static final int COLOR_FILL_GHOST = 0xFF7A3FBF;
    private static final long TEN_MINUTES_MS = 600_000L;

    private LivesHud() {
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        int max = ClientLivesData.max();
        if (max <= 0) return; // система выключена / данных ещё нет

        GuiGraphics graphics = event.getGuiGraphics();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();

        int x = width / 2 - BAR_WIDTH / 2;
        int y = height - 24; // полоска опыта: height-29..height-24; хотбар начинается с height-22

        graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, COLOR_BACK);
        int filled = Math.round(BAR_WIDTH * Math.min(1.0F, Math.max(0, ClientLivesData.lives()) / (float) max));
        if (filled > 0) {
            graphics.fill(x, y, x + filled, y + BAR_HEIGHT, ClientLivesData.isGhost() ? COLOR_FILL_GHOST : COLOR_FILL);
        }

        if (ClientLivesData.isGhost()) {
            long remaining = ClientLivesData.ghostRemainingMillis();
            // Шаг 10 минут: показываем ближайшие «десятки» вверх (30, 20, 10), а не плавный обратный отсчёт
            long minutes = ((remaining + TEN_MINUTES_MS - 1) / TEN_MINUTES_MS) * 10L;
            String text = "\u2620 До возрождения: " + minutes + " мин";
            int textWidth = mc.font.width(text);
            graphics.drawString(mc.font, text, (width - textWidth) / 2, height - 47, 0xFFB57BFF, true);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientLivesData.reset();
    }
}
