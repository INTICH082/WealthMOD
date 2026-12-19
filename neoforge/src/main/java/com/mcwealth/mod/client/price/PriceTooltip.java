package com.mcwealth.mod.client.price;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.Locale;

public final class PriceTooltip {

    private PriceTooltip() {
    }

    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        double unitPrice = ClientPriceCache.getPrice(itemId);
        if (unitPrice <= 0) {
            return;
        }
        String text = "$" + format(unitPrice);
        if (stack.getCount() > 1) {
            text += " (x" + stack.getCount() + " = $" + format(unitPrice * stack.getCount()) + ")";
        }
        event.getToolTip().add(Component.literal(text).withStyle(ChatFormatting.GREEN));
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }
}
