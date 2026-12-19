package com.mcwealth.mod.api;

import com.mcwealth.mod.MinecraftWealthMod;
import com.mcwealth.mod.economy.ContainerScanner;
import com.mcwealth.mod.economy.WealthCalculator;
import com.mcwealth.mod.economy.WealthCategory;
import com.mcwealth.mod.economy.WealthResult;
import com.mcwealth.mod.storage.LeaderboardEntry;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToDoubleFunction;

public final class WealthAPI {

    private WealthAPI() {
    }

    public static WealthResult getWealth(ServerPlayerEntity player) {
        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        return mod.autoUpdateService().recalculate(player);
    }

    public static Optional<Double> getCachedWealth(UUID playerId) {
        LeaderboardEntry entry = MinecraftWealthMod.getInstance().leaderboard().get(playerId);
        return entry == null ? Optional.empty() : Optional.of(entry.wealth());
    }

    public static void registerPrice(Item item, double price) {
        MinecraftWealthMod.getInstance().priceRegistry().setPrice(item, price);
    }

    public static void registerPrice(Identifier itemId, double price) {
        MinecraftWealthMod.getInstance().priceRegistry().setPrice(itemId, price);
    }

    public static double getPrice(Item item) {
        return MinecraftWealthMod.getInstance().priceRegistry().getPrice(item);
    }

    public static List<LeaderboardEntry> getLeaderboard(int count) {
        return MinecraftWealthMod.getInstance().leaderboard().top(count);
    }

    public static double getBankBalance(UUID playerId) {
        return MinecraftWealthMod.getInstance().economy().getBalance(playerId);
    }

    public static boolean hasBankBalance(UUID playerId, double amount) {
        return MinecraftWealthMod.getInstance().economy().has(playerId, amount);
    }

    public static void setBankBalance(UUID playerId, double amount) {
        MinecraftWealthMod.getInstance().economy().setBalance(playerId, amount);
    }

    public static double depositToBank(UUID playerId, double amount) {
        return MinecraftWealthMod.getInstance().economy().deposit(playerId, amount);
    }

    public static boolean withdrawFromBank(UUID playerId, double amount) {
        return MinecraftWealthMod.getInstance().economy().withdraw(playerId, amount);
    }

    public static boolean transferBankBalance(UUID fromPlayer, UUID toPlayer, double amount) {
        return MinecraftWealthMod.getInstance().economy().transfer(fromPlayer, toPlayer, amount);
    }

    /**
     * Registers a dynamic item price resolver (e.g. for enchanted gear, damaged tools, or custom mod components).
     */
    public static void registerItemValueResolver(ContainerScanner.ItemValueResolver resolver) {
        ContainerScanner.registerValueResolver(resolver);
    }

    /**
     * Registers an additional wealth source (e.g. Trinkets, backpacks, or an external economy bridge).
     */
    public static void registerExtraWealthSource(String id, WealthCategory category,
                                                 ToDoubleFunction<ServerPlayerEntity> evaluator) {
        WealthCalculator.registerExtraSource(new WealthCalculator.ExtraWealthSource(id, category, evaluator));
    }
}
