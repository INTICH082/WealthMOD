package com.mcwealth.mod.hud;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;

import java.util.Locale;

public final class WealthHud {

    private WealthHud() {
    }

    public static void register() {
        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            if (!WealthHudState.isVisible() || !WealthHudState.hasData()) {
                return;
            }
            MinecraftClient client = MinecraftClient.getInstance();
            String text = "$" + String.format(Locale.ROOT, "%,.2f", WealthHudState.lastTotal());
            int x = 8;
            int y = 8;
            int textWidth = client.textRenderer.getWidth(text);
            int padX = 6;
            int padY = 4;
            int boxW = textWidth + padX * 2 + 2;
            int boxH = client.textRenderer.fontHeight + padY * 2;
            int bx = x - 2;
            int by = y - 2;

            context.fill(bx, by, bx + boxW, by + boxH, 0xD9121722);
            context.fill(bx, by, bx + boxW, by + 1, 0xFF263042);
            context.fill(bx, by + boxH - 1, bx + boxW, by + boxH, 0xFF263042);
            context.fill(bx, by, bx + 2, by + boxH, 0xFF34D399);
            context.fill(bx + boxW - 1, by, bx + boxW, by + boxH, 0xFF263042);
            context.drawTextWithShadow(client.textRenderer, text, bx + padX + 1, by + padY, 0xFF34D399);
        });
    }
}
