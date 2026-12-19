package com.mcwealth.mod.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Locale;

public final class WealthHud {

    private WealthHud() {
    }

    public static void render(GuiGraphics graphics) {
        if (!WealthHudState.isVisible() || !WealthHudState.hasData()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        String text = "$" + String.format(Locale.ROOT, "%,.2f", WealthHudState.lastTotal());
        int x = 8;
        int y = 8;
        int textWidth = client.font.width(text);
        int padX = 6;
        int padY = 4;
        int boxW = textWidth + padX * 2 + 2;
        int boxH = client.font.lineHeight + padY * 2;
        int bx = x - 2;
        int by = y - 2;

        graphics.fill(bx, by, bx + boxW, by + boxH, 0xD9121722);
        graphics.fill(bx, by, bx + boxW, by + 1, 0xFF263042);
        graphics.fill(bx, by + boxH - 1, bx + boxW, by + boxH, 0xFF263042);
        graphics.fill(bx, by, bx + 2, by + boxH, 0xFF34D399);
        graphics.fill(bx + boxW - 1, by, bx + boxW, by + boxH, 0xFF263042);
        graphics.drawString(client.font, text, bx + padX + 1, by + padY, 0xFF34D399, true);
    }
}
