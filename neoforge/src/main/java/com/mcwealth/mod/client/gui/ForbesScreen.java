package com.mcwealth.mod.client.gui;

import com.mcwealth.mod.network.ForbesData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

public final class ForbesScreen extends Screen {

    private static final int ROW_HEIGHT = 18;
    private static final int CARD_BG = 0xF0121722;
    private static final int CARD_BORDER = 0xFF263042;

    private final List<ForbesData.Entry> entries;
    private int scrollOffset = 0;
    private int listTop;
    private int listBottom;

    public ForbesScreen(ForbesData data) {
        super(Component.translatable("gui.minecraftwealth.forbes.title"));
        this.entries = data.entries();
    }

    @Override
    protected void init() {
        listTop = 34;
        listBottom = height - 34;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 55, height - 26, 110, 20)
                .build());
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBlurredBackground(partialTick);
        graphics.fillGradient(0, 0, width, height, 0xCC0B0F17, 0xE0080B12);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 13, 0xFFF1F5F9);

        int panelLeft = width / 6;
        int panelRight = width - width / 6;
        int panelW = panelRight - panelLeft;
        int panelH = listBottom - listTop;

        graphics.fill(panelLeft, listTop, panelRight, listBottom, CARD_BG);
        graphics.fill(panelLeft, listTop, panelRight, listTop + 1, CARD_BORDER);
        graphics.fill(panelLeft, listBottom - 1, panelRight, listBottom, CARD_BORDER);
        graphics.fill(panelLeft, listTop, panelLeft + 1, listBottom, CARD_BORDER);
        graphics.fill(panelRight - 1, listTop, panelRight, listBottom, CARD_BORDER);

        graphics.enableScissor(panelLeft + 1, listTop + 1, panelRight - 1, listBottom - 1);
        int y = listTop + 2 - scrollOffset;
        for (ForbesData.Entry entry : entries) {
            if (y + ROW_HEIGHT >= listTop && y <= listBottom) {
                drawRow(graphics, entry, panelLeft + 2, panelRight - 2, y, mouseX, mouseY);
            }
            y += ROW_HEIGHT;
        }
        graphics.disableScissor();
    }

    private void drawRow(GuiGraphics graphics, ForbesData.Entry entry, int left, int right, int y, int mouseX, int mouseY) {
        boolean hovered = mouseX >= left && mouseX <= right && mouseY >= y && mouseY < y + ROW_HEIGHT;
        if (hovered) {
            graphics.fill(left, y, right, y + ROW_HEIGHT - 1, 0x22FFFFFF);
        } else if (entry.rank() % 2 == 0) {
            graphics.fill(left, y, right, y + ROW_HEIGHT - 1, 0x0AFFFFFF);
        }

        int rankColor = entry.rank() == 1 ? 0xFFFFD700 : entry.rank() == 2 ? 0xFFC0C0C0 : entry.rank() == 3 ? 0xFFCD7F32 : 0xFFCBD5E1;
        graphics.drawString(font, "#" + entry.rank(), left + 6, y + 5, rankColor, false);
        graphics.drawString(font, entry.playerName(), left + 46, y + 5, 0xFFF1F5F9, false);
        String wealth = "$" + String.format(Locale.ROOT, "%,.2f", entry.wealth());
        graphics.drawString(font, wealth, right - font.width(wealth) - 6, y + 5, 0xFF34D399, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int panelLeft = width / 6;
        int panelRight = width - width / 6;
        if (mouseX >= panelLeft && mouseX <= panelRight && mouseY >= listTop && mouseY <= listBottom) {
            int index = (int) ((mouseY - listTop - 2 + scrollOffset) / ROW_HEIGHT);
            if (index >= 0 && index < entries.size()) {
                ForbesData.Entry entry = entries.get(index);
                if (minecraft != null && minecraft.player != null) {
                    minecraft.player.connection.sendCommand("wealth graph " + entry.playerName());
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int contentHeight = entries.size() * ROW_HEIGHT + 4;
        int visibleHeight = listBottom - listTop;
        int maxScroll = Math.max(0, contentHeight - visibleHeight);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) (scrollY * ROW_HEIGHT * 2)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
