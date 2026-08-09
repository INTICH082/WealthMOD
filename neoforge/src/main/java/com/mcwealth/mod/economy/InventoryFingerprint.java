package com.mcwealth.mod.economy;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public final class InventoryFingerprint {

    private static final int MAX_DEPTH = 8;

    private InventoryFingerprint() {
    }

    public static long compute(ServerPlayer player) {
        long hash = 1125899906842597L;
        Inventory inventory = player.getInventory();

        hash = hashList(hash, inventory.items);
        hash = hashList(hash, inventory.armor);
        hash = hashList(hash, inventory.offhand);

        Container enderChest = player.getEnderChestInventory();
        for (int slot = 0; slot < enderChest.getContainerSize(); slot++) {
            hash = hashStack(hash, enderChest.getItem(slot), 0);
        }

        return hash;
    }

    private static long hashList(long hash, Iterable<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            hash = hashStack(hash, stack, 0);
        }
        return hash;
    }

    private static long hashStack(long hash, ItemStack stack, int depth) {
        if (stack == null || stack.isEmpty()) {
            return hash * 31;
        }
        hash = hash * 31 + BuiltInRegistries.ITEM.getId(stack.getItem());
        hash = hash * 31 + stack.getCount();

        if (depth < MAX_DEPTH) {
            ItemContainerContents container = stack.get(DataComponents.CONTAINER);
            if (container != null) {
                for (ItemStack inner : container.nonEmptyItems()) {
                    hash = hashStack(hash, inner, depth + 1);
                }
            }
        }
        return hash;
    }
}