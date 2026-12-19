package com.mcwealth.mod.economy;

import com.mcwealth.mod.storage.EconomyService;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ToDoubleFunction;

public final class WealthCalculator {

    /**
     * Extension point for including custom modded storage or currencies (e.g. Curios/Trinkets, backpacks,
     * external economy mods) in a player's net worth.
     */
    public record ExtraWealthSource(String id, WealthCategory category, ToDoubleFunction<ServerPlayerEntity> evaluator) {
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

    public WealthResult calculate(ServerPlayerEntity player) {
        WealthResult.Builder builder = WealthResult.builder(player.getUuid(), player.getGameProfile().getName());
        java.util.function.ObjDoubleConsumer<ItemStack> leafSink =
                (stack, value) -> builder.addItem(Registries.ITEM.getId(stack.getItem()).toString(), value);

        PlayerInventory inventory = player.getInventory();

        for (ItemStack stack : inventory.main) {
            builder.add(WealthCategory.INVENTORY, containerScanner.valueStack(stack, leafSink));
        }

        for (ItemStack stack : inventory.armor) {
            builder.add(WealthCategory.EQUIPMENT, containerScanner.valueStack(stack, leafSink));
        }

        for (ItemStack stack : inventory.offHand) {
            builder.add(WealthCategory.HAND, containerScanner.valueStack(stack, leafSink));
        }

        Inventory enderChest = player.getEnderChestInventory();
        for (int slot = 0; slot < enderChest.size(); slot++) {
            builder.add(WealthCategory.ENDER_CHEST, containerScanner.valueStack(enderChest.getStack(slot), leafSink));
        }

        builder.add(WealthCategory.BANK, economy.getBalance(player.getUuid()));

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