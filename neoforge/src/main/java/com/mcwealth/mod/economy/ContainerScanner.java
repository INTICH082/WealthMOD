package com.mcwealth.mod.economy;

// НЕ ПРОВЕРЕНО: точное имя компонента шулкера в Mojang-маппингах под вопросом.
// Предположение: DataComponents.CONTAINER / ItemContainerContents#nonEmptyItems().
// Не соберётся -- смотри реальное имя через Ctrl+Click на DataComponents.CONTAINER
// в декомпилированных исходниках, правка только в этом файле.
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.component.DataComponents;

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