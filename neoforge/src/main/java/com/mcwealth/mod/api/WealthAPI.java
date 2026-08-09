package com.mcwealth.mod.api;

import com.mcwealth.mod.MinecraftWealthModNeoForge;
import com.mcwealth.mod.economy.WealthResult;
import com.mcwealth.mod.storage.LeaderboardEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class WealthAPI {

    private WealthAPI() {
    }

    public static WealthResult getWealth(ServerPlayer player) {
        WealthResult result = MinecraftWealthModNeoForge.getInstance().wealthCache().getOrCompute(player);
        MinecraftWealthModNeoForge.getInstance().leaderboard().update(result.playerId(), result.playerName(), result.total());
        MinecraftWealthModNeoForge.getInstance().milestoneCriterion().trigger(player, result.total());
        NeoForge.EVENT_BUS.post(new WealthChangeEvent(player, result));
        return result;
    }

    public static Optional<Double> getCachedWealth(UUID playerId) {
        LeaderboardEntry entry = MinecraftWealthModNeoForge.getInstance().leaderboard().get(playerId);
        return entry == null ? Optional.empty() : Optional.of(entry.wealth());
    }

    public static void registerPrice(Item item, double price) {
        MinecraftWealthModNeoForge.getInstance().priceRegistry().setPrice(item, price);
    }

    public static void registerPrice(ResourceLocation itemId, double price) {
        MinecraftWealthModNeoForge.getInstance().priceRegistry().setPrice(itemId, price);
    }

    public static double getPrice(Item item) {
        return MinecraftWealthModNeoForge.getInstance().priceRegistry().getPrice(item);
    }

    public static List<LeaderboardEntry> getLeaderboard(int count) {
        return MinecraftWealthModNeoForge.getInstance().leaderboard().top(count);
    }

    public static double getBankBalance(UUID playerId) {
        return MinecraftWealthModNeoForge.getInstance().economy().getBalance(playerId);
    }

    public static boolean hasBankBalance(UUID playerId, double amount) {
        return MinecraftWealthModNeoForge.getInstance().economy().has(playerId, amount);
    }

    public static void setBankBalance(UUID playerId, double amount) {
        MinecraftWealthModNeoForge.getInstance().economy().setBalance(playerId, amount);
    }

    public static double depositToBank(UUID playerId, double amount) {
        return MinecraftWealthModNeoForge.getInstance().economy().deposit(playerId, amount);
    }

    public static boolean withdrawFromBank(UUID playerId, double amount) {
        return MinecraftWealthModNeoForge.getInstance().economy().withdraw(playerId, amount);
    }

    public static boolean transferBankBalance(UUID fromPlayer, UUID toPlayer, double amount) {
        return MinecraftWealthModNeoForge.getInstance().economy().transfer(fromPlayer, toPlayer, amount);
    }
}