package com.mcwealth.mod.client.gui;

import com.mcwealth.mod.network.ChartData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
        super(Component.literal(data.playerName()));
        this.data = data;
    }

    @Override
    protected void init() {
        closeCharts();
        computeLayout();

        String wealthLabel = Component.translatable("text.minecraftwealth.chart.total").getString();
        String rankLabel = Component.translatable("text.minecraftwealth.chart.rank").getString();
        historyChart = ChartTextureFactory.historyChart(
                data.history(), wealthLabel, rankLabel,
                Math.max(120, fullW - 8), Math.max(80, topRowH - 24));
        compositionChart = ChartTextureFactory.compositionChart(
                data.byCategory(),
                key -> Component.translatable("text.minecraftwealth.category." + key.toLowerCase(Locale.ROOT)).getString(),
                wealthLabel,
                Math.max(120, leftW - 8), Math.max(90, bottomRowH - 24));

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 55, height - 26, 110, 20)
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
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBlurredBackground(partialTick);
        graphics.fillGradient(0, 0, width, height, 0xCC0B0F17, 0xE0080B12);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        drawHeader(graphics);
        drawHistoryCard(graphics, margin, topRowY, fullW, topRowH);
        drawCompositionCard(graphics, margin, bottomRowY, leftW, bottomRowH);
        ItemStack hovered = drawTopItemsCard(graphics, rightX, bottomRowY, rightW, bottomRowH, mouseX, mouseY);
        if (hovered != null) {
            graphics.renderTooltip(font, hovered, mouseX, mouseY);
        }
    }

    private void drawHeader(GuiGraphics graphics) {
        int cy = 15;
        String name = data.playerName();
        graphics.drawString(font, name, margin, cy, 0xFFF1F5F9, true);
        int nameEnd = margin + font.width(name) + 8;

        int latestRank = latestRank();
        if (latestRank > 0) {
            String rankText = "#" + latestRank;
            int rw = font.width(rankText) + 10;
            int ry = cy - 2;
            graphics.fill(nameEnd, ry, nameEnd + rw, ry + 13, 0x33F59E0B);
            drawBorder(graphics, nameEnd, ry, rw, 13, 0x99F59E0B);
            graphics.drawString(font, rankText, nameEnd + 5, cy, AMBER, false);
        }

        String totalText = "$" + format(data.total());
        int tw = font.width(totalText) + 16;
        int tx = width - margin - tw;
        int ty = cy - 4;
        graphics.fill(tx, ty, tx + tw, ty + 16, 0x2634D399);
        drawBorder(graphics, tx, ty, tw, 16, 0x8834D399);
        graphics.drawString(font, totalText, tx + 8, cy, EMERALD, true);

        graphics.fill(margin, headerBottom - 2, width - margin, headerBottom - 1, CARD_BORDER);
    }

    private void drawHistoryCard(GuiGraphics graphics, int x, int y, int w, int h) {
        drawCard(graphics, x, y, w, h, Component.translatable("text.minecraftwealth.chart.history"));
        if (historyChart == null) {
            graphics.drawCenteredString(font, Component.translatable("text.minecraftwealth.chart.empty"),
                    x + w / 2, y + h / 2 - 2, 0xFFCBD5E1);
            graphics.drawCenteredString(font, Component.translatable("text.minecraftwealth.chart.history_hint"),
                    x + w / 2, y + h / 2 + 10, 0xFF64748B);
            return;
        }
        graphics.blit(historyChart.textureId(), x + 4, y + 20, w - 8, h - 24,
                0, 0, historyChart.width(), historyChart.height(), historyChart.width(), historyChart.height());
    }

    private void drawCompositionCard(GuiGraphics graphics, int x, int y, int w, int h) {
        drawCard(graphics, x, y, w, h, Component.translatable("text.minecraftwealth.chart.composition"));
        if (compositionChart == null) {
            graphics.drawCenteredString(font, Component.translatable("text.minecraftwealth.chart.empty"),
                    x + w / 2, y + h / 2 + 4, 0xFF64748B);
            return;
        }
        graphics.blit(compositionChart.textureId(), x + 4, y + 20, w - 8, h - 24,
                0, 0, compositionChart.width(), compositionChart.height(), compositionChart.width(), compositionChart.height());
    }

    private ItemStack drawTopItemsCard(GuiGraphics graphics, int x, int y, int w, int h, int mouseX, int mouseY) {
        drawCard(graphics, x, y, w, h, Component.translatable("text.minecraftwealth.chart.items"));

        List<ChartData.ItemEntry> items = data.topItems();
        if (items == null || items.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable("text.minecraftwealth.chart.empty"),
                    x + w / 2, y + h / 2 + 4, 0xFF64748B);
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
                graphics.fill(innerX, rowY, innerX + innerW, rowY + ICON_ROW_HEIGHT - 1, ROW_HOVER);
            } else if (idx % 2 == 1) {
                graphics.fill(innerX, rowY, innerX + innerW, rowY + ICON_ROW_HEIGHT - 1, ROW_ALT);
            }

            ItemStack stack = resolveStack(item.itemId());
            graphics.renderItem(stack, innerX + 2, rowY + 2);

            String itemName = stack.isEmpty() ? item.itemId() : stack.getHoverName().getString();
            String trimmedName = font.plainSubstrByWidth(itemName, barMaxWidth);
            graphics.drawString(font, trimmedName, barX, rowY + 2, 0xFFE2E8F0, false);

            int trackY = rowY + 13;
            graphics.fill(barX, trackY, barX + barMaxWidth, trackY + 3, TRACK_BG);
            int barWidth = Math.max(2, (int) Math.round(item.value() / max * barMaxWidth));
            graphics.fill(barX, trackY, barX + barWidth, trackY + 3, EMERALD);

            String valueText = ChartTextureFactory.formatCompact(item.value());
            graphics.drawString(font, valueText, innerX + innerW - font.width(valueText) - 4, rowY + 2, EMERALD, false);

            String pctText = String.format(Locale.ROOT, "%.0f%%", item.value() / totalItemValue * 100.0);
            graphics.drawString(font, pctText, innerX + innerW - font.width(pctText) - 4, rowY + 11, 0xFF64748B, false);

            if (hovered && !stack.isEmpty()) {
                hoveredStack = stack;
            }

            rowY += ICON_ROW_HEIGHT;
            idx++;
        }

        return hoveredStack;
    }

    private void drawCard(GuiGraphics graphics, int x, int y, int w, int h, Component title) {
        graphics.fill(x, y, x + w, y + h, CARD_BG);
        drawBorder(graphics, x, y, w, h, CARD_BORDER);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, CARD_HIGHLIGHT);
        graphics.drawString(font, title, x + 9, y + 6, 0xFFE2E8F0, false);
        graphics.fill(x + 8, y + 17, x + w - 8, y + 18, 0xFF1E293B);
    }

    private static void drawBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private int latestRank() {
        List<ChartData.HistoryEntry> history = data.history();
        if (history == null || history.isEmpty()) {
            return -1;
        }
        return history.get(history.size() - 1).rank();
    }

    private static ItemStack resolveStack(String itemId) {
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
