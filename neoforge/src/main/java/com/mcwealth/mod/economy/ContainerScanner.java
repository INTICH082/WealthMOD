package com.mcwealth.mod.economy;

// UNCERTAIN AREA: the exact Mojang-mapped name for the shulker-box "container contents"
// data component and its accessor method is the part of this file I'm least sure of.
// Best guess below: DataComponents.CONTAINER / ItemContainerContents#nonEmptyItems().
// If this doesn't compile, check the component's real name/accessor in your IDE's
// Minecraft sources (Ctrl+Click on DataComponents.CONTAINER) and fix just this file --
// nothing else in the module depends on the exact shape of this class.
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.component.DataComponents;

import java.util.function.ObjDoubleConsumer;

public final class ContainerScanner {

    private static final int MAX_DEPTH = 8;

    private final PriceRegistry prices;

    public ContainerScanner(PriceRegistry prices) {
        this.prices = prices;
    }

    public double valueStack(ItemStack stack, ObjDoubleConsumer<ItemStack> leafSink) {
        return valueStack(stack, leafSink, 0);
    }

    private double valueStack(ItemStack stack, ObjDoubleConsumer<ItemStack> leafSink, int depth) {
        if (stack == null || stack.isEmpty()) {
            return 0.0D;
        }

        double unitPrice = prices.getPrice(stack.getItem());
        double total = unitPrice * stack.getCount();
        if (unitPrice != 0.0D && leafSink != null) {
            leafSink.accept(stack, total);
        }

        if (depth < MAX_DEPTH) {
            ItemContainerContents container = stack.get(DataComponents.CONTAINER);
            if (container != null) {
                for (ItemStack inner : container.nonEmptyItems()) {
                    total += valueStack(inner, leafSink, depth + 1);
                }
            }
        }

        return total;
    }
}