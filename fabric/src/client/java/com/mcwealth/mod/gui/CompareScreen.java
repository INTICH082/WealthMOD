package com.mcwealth.mod.gui;

import com.mcwealth.mod.network.CompareData;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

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
        super(Text.literal(data.selfName() + " vs " + data.otherName()));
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
                    key -> Text.translatable("text.minecraftwealth.category." + key.toLowerCase(Locale.ROOT)).getString(),
                    Math.max(160, panelWidth - 8), Math.max(100, panelHeight - 24));
        }

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close())
                .dimensions(width / 2 - 55, height - 26, 110, 20)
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
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        this.applyBlur(delta);
        context.fillGradient(0, 0, width, height, 0xCC0B0F17, 0xE0080B12);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        int halfGap = 6;
        int cardW = (panelWidth - halfGap * 2) / 2;
        drawPlayerCard(context, margin, 12, cardW, 38, data.selfName(), data.selfTotal(), EMERALD, true);
        drawPlayerCard(context, margin + cardW + halfGap * 2, 12, cardW, 38, data.otherName(), data.otherTotal(), ROSE, data.otherOnline());

        // Delta badge
        double diff = data.selfTotal() - data.otherTotal();
        String diffText;
        int diffFg;
        int diffBg;
        int diffBorder;
        if (diff > 0) {
            diffText = Text.translatable("text.minecraftwealth.compare.richer", format(diff)).getString();
            diffFg = EMERALD;
            diffBg = 0x2634D399;
            diffBorder = 0x8834D399;
        } else if (diff < 0) {
            diffText = Text.translatable("text.minecraftwealth.compare.poorer", format(-diff)).getString();
            diffFg = ROSE;
            diffBg = 0x26FB7185;
            diffBorder = 0x88FB7185;
        } else {
            diffText = Text.translatable("text.minecraftwealth.compare.equal").getString();
            diffFg = 0xFFE2E8F0;
            diffBg = 0x2694A3B8;
            diffBorder = 0x8894A3B8;
        }
        int pillW = textRenderer.getWidth(diffText) + 18;
        int pillX = width / 2 - pillW / 2;
        int pillY = 55;
        context.fill(pillX, pillY, pillX + pillW, pillY + 15, diffBg);
        drawBorder(context, pillX, pillY, pillW, 15, diffBorder);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(diffText), width / 2, pillY + 4, diffFg);

        // Main comparison chart card
        context.fill(margin, panelTop, margin + panelWidth, panelTop + panelHeight, CARD_BG);
        drawBorder(context, margin, panelTop, panelWidth, panelHeight, CARD_BORDER);
        context.fill(margin + 1, panelTop + 1, margin + panelWidth - 1, panelTop + 2, CARD_HIGHLIGHT);
        context.drawText(textRenderer, Text.translatable("text.minecraftwealth.chart.composition"), margin + 9, panelTop + 6, 0xFFE2E8F0, false);
        context.fill(margin + 8, panelTop + 17, margin + panelWidth - 8, panelTop + 18, 0xFF1E293B);

        if (chart != null) {
            int imgX = margin + 4;
            int imgY = panelTop + 20;
            int imgW = panelWidth - 8;
            int imgH = panelHeight - 24;
            context.drawTexture(chart.textureId(), imgX, imgY, imgW, imgH,
                    0, 0, chart.width(), chart.height(), chart.width(), chart.height());
        } else {
            context.drawCenteredTextWithShadow(textRenderer, Text.translatable("text.minecraftwealth.compare.no_breakdown"),
                    width / 2, panelTop + panelHeight / 2, 0xFF64748B);
        }
    }

    private void drawPlayerCard(DrawContext context, int x, int y, int w, int h,
                                String name, double total, int accent, boolean online) {
        context.fill(x, y, x + w, y + h, CARD_BG);
        drawBorder(context, x, y, w, h, CARD_BORDER);
        context.fill(x, y, x + 3, y + h, accent);

        String displayName = name + (online ? "" : " " + Text.translatable("text.minecraftwealth.compare.offline").getString());
        context.drawText(textRenderer, Text.literal(textRenderer.trimToWidth(displayName, w - 16)), x + 10, y + 8, 0xFFCBD5E1, false);
        context.drawTextWithShadow(textRenderer, Text.literal("$" + format(total)), x + 10, y + 21, accent);
    }

    private static void drawBorder(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y, x + 1, y + h, color);
        context.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
