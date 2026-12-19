package com.mcwealth.mod.gui;

import com.mcwealth.mod.network.ChartData;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Locale;

public final class WealthChartsScreen extends Screen {

    private static final int CARD_BG = 0xF0121722;
    private static final int CARD_BORDER = 0xFF263042;
    private static final int CARD_HIGHLIGHT = 0x1AFFFFFF;
    private static final int EMERALD = 0xFF34D399;
    private static final int AMBER = 0xFFF59E0B;
    private static final int TRACK_BG = 0xFF1C2433;
    private static final int ROW_HOVER = 0x18FFFFFF;
    private static final int ROW_ALT = 0x0AFFFFFF;
    private static final int ICON_ROW_HEIGHT = 20;

    private final ChartData data;

    private ChartTextureFactory.RenderedChart historyChart;
    private ChartTextureFactory.RenderedChart compositionChart;

    private int margin;
    private int headerBottom;
    private int gap;
    private int fullW;
    private int topRowY;
    private int topRowH;
    private int bottomRowY;
    private int bottomRowH;
    private int leftW;
    private int rightX;
    private int rightW;

    public WealthChartsScreen(ChartData data) {
        super(Text.literal(data.playerName()));
        this.data = data;
    }

    @Override
    protected void init() {
        closeCharts();
        computeLayout();

        String wealthLabel = Text.translatable("text.minecraftwealth.chart.total").getString();
        String rankLabel = Text.translatable("text.minecraftwealth.chart.rank").getString();
        historyChart = ChartTextureFactory.historyChart(
                data.history(), wealthLabel, rankLabel,
                Math.max(120, fullW - 8), Math.max(80, topRowH - 24));
        compositionChart = ChartTextureFactory.compositionChart(
                data.byCategory(),
                key -> Text.translatable("text.minecraftwealth.category." + key.toLowerCase(Locale.ROOT)).getString(),
                wealthLabel,
                Math.max(120, leftW - 8), Math.max(90, bottomRowH - 24));

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close())
                .dimensions(width / 2 - 55, height - 26, 110, 20)
                .build());
    }

    private void computeLayout() {
        margin = Math.max(12, Math.min(28, width / 32));
        gap = 8;
        headerBottom = 38;
        fullW = width - margin * 2;
        int contentTop = headerBottom + 4;
        int contentBottom = height - 34;
        int contentH = Math.max(160, contentBottom - contentTop);

        topRowY = contentTop;
        topRowH = Math.max(82, (int) (contentH * 0.44));
        bottomRowY = topRowY + topRowH + gap;
        bottomRowH = Math.max(94, contentBottom - bottomRowY);

        leftW = Math.max(140, (int) ((fullW - gap) * 0.46));
        rightX = margin + leftW + gap;
        rightW = fullW - leftW - gap;
    }

    @Override
    public void removed() {
        closeCharts();
    }

    private void closeCharts() {
        if (historyChart != null) {
            historyChart.close();
            historyChart = null;
        }
        if (compositionChart != null) {
            compositionChart.close();
            compositionChart = null;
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

        drawHeader(context);
        drawHistoryCard(context, margin, topRowY, fullW, topRowH);
        drawCompositionCard(context, margin, bottomRowY, leftW, bottomRowH);
        ItemStack hovered = drawTopItemsCard(context, rightX, bottomRowY, rightW, bottomRowH, mouseX, mouseY);
        if (hovered != null) {
            context.drawItemTooltip(textRenderer, hovered, mouseX, mouseY);
        }
    }

    private void drawHeader(DrawContext context) {
        int cy = 15;
        String name = data.playerName();
        context.drawTextWithShadow(textRenderer, Text.literal(name), margin, cy, 0xFFF1F5F9);
        int nameEnd = margin + textRenderer.getWidth(name) + 8;

        int latestRank = latestRank();
        if (latestRank > 0) {
            String rankText = "#" + latestRank;
            int rw = textRenderer.getWidth(rankText) + 10;
            int ry = cy - 2;
            context.fill(nameEnd, ry, nameEnd + rw, ry + 13, 0x33F59E0B);
            drawBorder(context, nameEnd, ry, rw, 13, 0x99F59E0B);
            context.drawText(textRenderer, Text.literal(rankText), nameEnd + 5, cy, AMBER, false);
        }

        String totalText = "$" + format(data.total());
        int tw = textRenderer.getWidth(totalText) + 16;
        int tx = width - margin - tw;
        int ty = cy - 4;
        context.fill(tx, ty, tx + tw, ty + 16, 0x2634D399);
        drawBorder(context, tx, ty, tw, 16, 0x8834D399);
        context.drawTextWithShadow(textRenderer, Text.literal(totalText), tx + 8, cy, EMERALD);

        context.fill(margin, headerBottom - 2, width - margin, headerBottom - 1, CARD_BORDER);
    }

    private void drawHistoryCard(DrawContext context, int x, int y, int w, int h) {
        drawCard(context, x, y, w, h, Text.translatable("text.minecraftwealth.chart.history"));
        if (historyChart == null) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.translatable("text.minecraftwealth.chart.empty"), x + w / 2, y + h / 2 - 2, 0xFFCBD5E1);
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.translatable("text.minecraftwealth.chart.history_hint"), x + w / 2, y + h / 2 + 10, 0xFF64748B);
            return;
        }
        int imgX = x + 4;
        int imgY = y + 20;
        int imgW = w - 8;
        int imgH = h - 24;
        context.drawTexture(historyChart.textureId(), imgX, imgY, imgW, imgH,
                0, 0, historyChart.width(), historyChart.height(), historyChart.width(), historyChart.height());
    }

    private void drawCompositionCard(DrawContext context, int x, int y, int w, int h) {
        drawCard(context, x, y, w, h, Text.translatable("text.minecraftwealth.chart.composition"));
        if (compositionChart == null) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.translatable("text.minecraftwealth.chart.empty"), x + w / 2, y + h / 2 + 4, 0xFF64748B);
            return;
        }
        int imgX = x + 4;
        int imgY = y + 20;
        int imgW = w - 8;
        int imgH = h - 24;
        context.drawTexture(compositionChart.textureId(), imgX, imgY, imgW, imgH,
                0, 0, compositionChart.width(), compositionChart.height(), compositionChart.width(), compositionChart.height());
    }

    private ItemStack drawTopItemsCard(DrawContext context, int x, int y, int w, int h, int mouseX, int mouseY) {
        drawCard(context, x, y, w, h, Text.translatable("text.minecraftwealth.chart.items"));

        List<ChartData.ItemEntry> items = data.topItems();
        if (items == null || items.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.translatable("text.minecraftwealth.chart.empty"), x + w / 2, y + h / 2 + 4, 0xFF64748B);
            return null;
        }

        double max = items.stream().mapToDouble(ChartData.ItemEntry::value).max().orElse(1.0D);
        double totalItemValue = Math.max(1.0D, items.stream().mapToDouble(ChartData.ItemEntry::value).sum());
        if (max <= 0) {
            max = 1.0D;
        }

        int listTop = y + 22;
        int innerX = x + 6;
        int innerW = w - 12;
        int iconSize = 16;
        int rightColW = 72;
        int barX = innerX + iconSize + 6;
        int barMaxWidth = Math.max(24, innerW - (barX - innerX) - rightColW - 8);

        ItemStack hoveredStack = null;
        int rowY = listTop;
        int idx = 0;

        for (ChartData.ItemEntry item : items) {
            if (rowY + ICON_ROW_HEIGHT > y + h - 4) {
                break;
            }
            boolean hovered = mouseX >= innerX && mouseX < innerX + innerW && mouseY >= rowY && mouseY < rowY + ICON_ROW_HEIGHT;
            if (hovered) {
                context.fill(innerX, rowY, innerX + innerW, rowY + ICON_ROW_HEIGHT - 1, ROW_HOVER);
            } else if (idx % 2 == 1) {
                context.fill(innerX, rowY, innerX + innerW, rowY + ICON_ROW_HEIGHT - 1, ROW_ALT);
            }

            ItemStack stack = resolveStack(item.itemId());
            context.drawItem(stack, innerX + 2, rowY + 2);

            String itemName = stack.isEmpty() ? item.itemId() : stack.getName().getString();
            String trimmedName = textRenderer.trimToWidth(itemName, barMaxWidth);
            context.drawText(textRenderer, Text.literal(trimmedName), barX, rowY + 2, 0xFFE2E8F0, false);

            int trackY = rowY + 13;
            context.fill(barX, trackY, barX + barMaxWidth, trackY + 3, TRACK_BG);
            int barWidth = Math.max(2, (int) Math.round(item.value() / max * barMaxWidth));
            context.fill(barX, trackY, barX + barWidth, trackY + 3, EMERALD);

            String valueText = ChartTextureFactory.formatCompact(item.value());
            int vw = textRenderer.getWidth(valueText);
            context.drawText(textRenderer, Text.literal(valueText), innerX + innerW - vw - 4, rowY + 2, EMERALD, false);

            String pctText = String.format(Locale.ROOT, "%.0f%%", item.value() / totalItemValue * 100.0);
            int pw = textRenderer.getWidth(pctText);
            context.drawText(textRenderer, Text.literal(pctText), innerX + innerW - pw - 4, rowY + 11, 0xFF64748B, false);

            if (hovered && !stack.isEmpty()) {
                hoveredStack = stack;
            }

            rowY += ICON_ROW_HEIGHT;
            idx++;
        }

        return hoveredStack;
    }

    private void drawCard(DrawContext context, int x, int y, int w, int h, Text title) {
        context.fill(x, y, x + w, y + h, CARD_BG);
        drawBorder(context, x, y, w, h, CARD_BORDER);
        context.fill(x + 1, y + 1, x + w - 1, y + 2, CARD_HIGHLIGHT);
        context.drawText(textRenderer, title, x + 9, y + 6, 0xFFE2E8F0, false);
        context.fill(x + 8, y + 17, x + w - 8, y + 18, 0xFF1E293B);
    }

    private static void drawBorder(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y, x + 1, y + h, color);
        context.fill(x + w - 1, y, x + w, y + h, color);
    }

    private int latestRank() {
        List<ChartData.HistoryEntry> history = data.history();
        if (history == null || history.isEmpty()) {
            return -1;
        }
        return history.get(history.size() - 1).rank();
    }

    private static ItemStack resolveStack(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Item item = Registries.ITEM.getOrEmpty(id).orElse(Items.AIR);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
