package com.mcwealth.mod.economy;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ObjDoubleConsumer;

public final class ContainerScanner {

    /**
     * Extension point for pricing items dynamically using DataComponents/NBT (e.g. enchantments, durability,
     * stored energy, custom mod currencies). Returns the effective unit price for the given stack.
     */
    @FunctionalInterface
    public interface ItemValueResolver {
        double resolveUnitPrice(ItemStack stack, double baseUnitPrice);
    }

    private static final int MAX_DEPTH = 8;
    private static final List<ItemValueResolver> VALUE_RESOLVERS = new CopyOnWriteArrayList<>();

    private final PriceRegistry prices;

    public ContainerScanner(PriceRegistry prices) {
        this.prices = prices;
    }

    public static void registerValueResolver(ItemValueResolver resolver) {
        VALUE_RESOLVERS.add(resolver);
    }

    public double valueStack(ItemStack stack, ObjDoubleConsumer<ItemStack> leafSink) {
        return valueStack(stack, leafSink, 0);
    }

    private double valueStack(ItemStack stack, ObjDoubleConsumer<ItemStack> leafSink, int depth) {
        if (stack == null || stack.isEmpty()) {
            return 0.0D;
        }

        double unitPrice = prices.getPrice(stack.getItem());
        for (ItemValueResolver resolver : VALUE_RESOLVERS) {
            double override = resolver.resolveUnitPrice(stack, unitPrice);
            if (Double.isFinite(override) && override >= 0.0D) {
                unitPrice = override;
            }
        }
        double total = unitPrice * stack.getCount();
        if (unitPrice != 0.0D && leafSink != null) {
            leafSink.accept(stack, total);
        }

        if (depth < MAX_DEPTH) {
            ContainerComponent container = stack.get(DataComponentTypes.CONTAINER);
            if (container != null) {
                for (ItemStack inner : container.iterateNonEmpty()) {
                    total += valueStack(inner, leafSink, depth + 1);
                }
            }
        }

        return total;
    }
}