package com.mcwealth.mod.economy;

import com.mcwealth.mod.storage.EconomyService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ToDoubleFunction;

public final class WealthCalculator {

    /**
     * Extension point for including custom modded storage or currencies (e.g. Curios, backpacks,
     * external economy mods) in a player's net worth.
     */
    public record ExtraWealthSource(String id, WealthCategory category, ToDoubleFunction<ServerPlayer> evaluator) {
    }

    private static final List<ExtraWealthSource> EXTRA_SOURCES = new CopyOnWriteArrayList<>();

    private final PriceRegistry prices;
    private final ContainerScanner containerScanner;
    private final EconomyService economy;

    public WealthCalculator(PriceRegistry prices, EconomyService economy) {
        this.prices = prices;
        this.economy = economy;
        this.containerScanner = new ContainerScanner(prices);
    }

    public static void registerExtraSource(ExtraWealthSource source) {
        EXTRA_SOURCES.add(source);
    }

    public WealthResult calculate(ServerPlayer player) {
        WealthResult.Builder builder = WealthResult.builder(player.getUUID(), player.getGameProfile().getName());
        java.util.function.ObjDoubleConsumer<ItemStack> leafSink =
                (stack, value) -> builder.addItem(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), value);

        Inventory inventory = player.getInventory();

        for (ItemStack stack : inventory.items) {
            builder.add(WealthCategory.INVENTORY, containerScanner.valueStack(stack, leafSink));
        }

        for (ItemStack stack : inventory.armor) {
            builder.add(WealthCategory.EQUIPMENT, containerScanner.valueStack(stack, leafSink));
        }

        for (ItemStack stack : inventory.offhand) {
            builder.add(WealthCategory.HAND, containerScanner.valueStack(stack, leafSink));
        }

        Container enderChest = player.getEnderChestInventory();
        for (int slot = 0; slot < enderChest.getContainerSize(); slot++) {
            builder.add(WealthCategory.ENDER_CHEST, containerScanner.valueStack(enderChest.getItem(slot), leafSink));
        }

        builder.add(WealthCategory.BANK, economy.getBalance(player.getUUID()));

        for (ExtraWealthSource source : EXTRA_SOURCES) {
            double extra = source.evaluator().applyAsDouble(player);
            if (Double.isFinite(extra) && extra > 0.0D) {
                builder.add(source.category(), extra);
            }
        }

        return builder.build();
    }

    public PriceRegistry prices() {
        return prices;
    }
}