package com.mcwealth.mod.economy;

import com.mcwealth.mod.storage.EconomyService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class WealthCalculator {

    private final PriceRegistry prices;
    private final ContainerScanner containerScanner;
    private final EconomyService economy;

    public WealthCalculator(PriceRegistry prices, EconomyService economy) {
        this.prices = prices;
        this.economy = economy;
        this.containerScanner = new ContainerScanner(prices);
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

        return builder.build();
    }

    public PriceRegistry prices() {
        return prices;
    }
}