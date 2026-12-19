package com.mcwealth.mod.client.gui;

import com.mcwealth.mod.network.CompareData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.Map;

public final class CompareScreen extends Screen {

    private static final int CARD_BG = 0xF0121722;
    private static final int CARD_BORDER = 0xFF263042;
    private static final int CARD_HIGHLIGHT = 0x1AFFFFFF;
    private static final int EMERALD = 0xFF34D399;
    private static final int ROSE = 0xFFFB7185;

    private final CompareData data;
    private ChartTextureFactory.RenderedChart chart;

    private int margin;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;

    public CompareScreen(CompareData data) {
        super(Component.literal(data.selfName() + " vs " + data.otherName()));
        this.data = data;
    }

    @Override
    protected void init() {
        closeChart();
        margin = Math.max(14, Math.min(28, width / 30));
        panelTop = 76;
        panelWidth = width - margin * 2;
        panelHeight = Math.max(100, height - panelTop - 36);

        if (data.otherOnline() && hasNonZero(data.otherByCategory())) {
            chart = ChartTextureFactory.compareChart(
                    data.selfName(), data.selfByCategory(),
                    data.otherName(), data.otherByCategory(),
                    key -> Component.translatable("text.minecraftwealth.category." + key.toLowerCase(Locale.ROOT)).getString(),
                    Math.max(160, panelWidth - 8), Math.max(100, panelHeight - 24));
        }

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 55, height - 26, 110, 20)
                .build());
    }

    private static boolean hasNonZero(Map<String, Double> map) {
        return map != null && map.values().stream().anyMatch(v -> v > 0);
    }

    @Override
    public void removed() {
        closeChart();
    }

    private void closeChart() {
        if (chart != null) {
            chart.close();
            chart = null;
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBlurredBackground(partialTick);
        graphics.fillGradient(0, 0, width, height, 0xCC0B0F17, 0xE0080B12);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int halfGap = 6;
        int cardW = (panelWidth - halfGap * 2) / 2;
        drawPlayerCard(graphics, margin, 12, cardW, 38, data.selfName(), data.selfTotal(), EMERALD, true);
        drawPlayerCard(graphics, margin + cardW + halfGap * 2, 12, cardW, 38, data.otherName(), data.otherTotal(), ROSE, data.otherOnline());

        double diff = data.selfTotal() - data.otherTotal();
        String diffText;
        int diffFg;
        int diffBg;
        int diffBorder;
        if (diff > 0) {
            diffText = Component.translatable("text.minecraftwealth.compare.richer", format(diff)).getString();
            diffFg = EMERALD;
            diffBg = 0x2634D399;
            diffBorder = 0x8834D399;
        } else if (diff < 0) {
            diffText = Component.translatable("text.minecraftwealth.compare.poorer", format(-diff)).getString();
            diffFg = ROSE;
            diffBg = 0x26FB7185;
            diffBorder = 0x88FB7185;
        } else {
            diffText = Component.translatable("text.minecraftwealth.compare.equal").getString();
            diffFg = 0xFFE2E8F0;
            diffBg = 0x2694A3B8;
            diffBorder = 0x8894A3B8;
        }
        int pillW = font.width(diffText) + 18;
        int pillX = width / 2 - pillW / 2;
        int pillY = 55;
        graphics.fill(pillX, pillY, pillX + pillW, pillY + 15, diffBg);
        drawBorder(graphics, pillX, pillY, pillW, 15, diffBorder);
        graphics.drawCenteredString(font, diffText, width / 2, pillY + 4, diffFg);

        graphics.fill(margin, panelTop, margin + panelWidth, panelTop + panelHeight, CARD_BG);
        drawBorder(graphics, margin, panelTop, panelWidth, panelHeight, CARD_BORDER);
        graphics.fill(margin + 1, panelTop + 1, margin + panelWidth - 1, panelTop + 2, CARD_HIGHLIGHT);
        graphics.drawString(font, Component.translatable("text.minecraftwealth.chart.composition"), margin + 9, panelTop + 6, 0xFFE2E8F0, false);
        graphics.fill(margin + 8, panelTop + 17, margin + panelWidth - 8, panelTop + 18, 0xFF1E293B);

        if (chart != null) {
            graphics.blit(chart.textureId(), margin + 4, panelTop + 20, panelWidth - 8, panelHeight - 24,
                    0, 0, chart.width(), chart.height(), chart.width(), chart.height());
        } else {
            graphics.drawCenteredString(font, Component.translatable("text.minecraftwealth.compare.no_breakdown"),
                    width / 2, panelTop + panelHeight / 2, 0xFF64748B);
        }
    }

    private void drawPlayerCard(GuiGraphics graphics, int x, int y, int w, int h,
                                String name, double total, int accent, boolean online) {
        graphics.fill(x, y, x + w, y + h, CARD_BG);
        drawBorder(graphics, x, y, w, h, CARD_BORDER);
        graphics.fill(x, y, x + 3, y + h, accent);

        String displayName = name + (online ? "" : " " + Component.translatable("text.minecraftwealth.compare.offline").getString());
        graphics.drawString(font, font.plainSubstrByWidth(displayName, w - 16), x + 10, y + 8, 0xFFCBD5E1, false);
        graphics.drawString(font, "$" + format(total), x + 10, y + 21, accent, true);
    }

    private static void drawBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
