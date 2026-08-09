package com.mcwealth.mod.command;

import com.mcwealth.mod.MinecraftWealthModNeoForge;
import com.mcwealth.mod.advancement.WealthMilestoneCriterion;
import com.mcwealth.mod.economy.WealthCategory;
import com.mcwealth.mod.economy.WealthResult;
import com.mcwealth.mod.storage.LeaderboardEntry;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

public final class ModCommands {

    private static final int DEFAULT_FORBES_SIZE = 50;
    private static final long GRAPH_COOLDOWN_MS = 2000;
    private static final RateLimiter RATE_LIMITER = new RateLimiter();

    private ModCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("wealth")
                .executes(ctx -> showWealth(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> showWealth(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))
                .then(Commands.literal("reload")
                        .requires(source -> source.hasPermission(2))
                        .executes(ModCommands::reload))
                .then(Commands.literal("compare")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(ModCommands::compare)))
                .then(Commands.literal("pay")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01))
                                        .executes(ModCommands::pay))))
                .then(Commands.literal("economy")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("give")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                                .executes(ctx -> economyGive(ctx.getSource(),
                                                        EntityArgument.getPlayer(ctx, "player"),
                                                        DoubleArgumentType.getDouble(ctx, "amount"))))))
                        .then(Commands.literal("take")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                                .executes(ctx -> economyTake(ctx.getSource(),
                                                        EntityArgument.getPlayer(ctx, "player"),
                                                        DoubleArgumentType.getDouble(ctx, "amount"))))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                                .executes(ctx -> economySet(ctx.getSource(),
                                                        EntityArgument.getPlayer(ctx, "player"),
                                                        DoubleArgumentType.getDouble(ctx, "amount")))))))
                .then(Commands.literal("discord")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("test")
                                .executes(ModCommands::discordTest))));

        dispatcher.register(Commands.literal("forbes")
                .executes(ctx -> showLeaderboard(ctx.getSource(), DEFAULT_FORBES_SIZE))
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 100))
                        .executes(ctx -> showLeaderboard(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "count")))));
    }

    private static int showWealth(CommandSourceStack source, ServerPlayer target) {
        WealthResult result = MinecraftWealthModNeoForge.getInstance().wealthCache().getOrCompute(target);
        MinecraftWealthModNeoForge.getInstance().leaderboard().update(result.playerId(), result.playerName(), result.total());
        MinecraftWealthModNeoForge.getInstance().milestoneCriterion().trigger(target, result.total());

        boolean self = source.getEntity() instanceof ServerPlayer requester && requester.getUUID().equals(target.getUUID());
        if (self) {
            source.sendSuccess(() -> Component.literal("Your wealth: " + format(result.total())), false);
        } else {
            source.sendSuccess(() -> Component.literal(target.getGameProfile().getName() + "'s wealth: " + format(result.total())), false);
        }

        source.sendSuccess(() -> Component.literal("Breakdown:"), false);
        for (WealthCategory category : WealthCategory.values()) {
            double value = result.byCategory().getOrDefault(category, 0.0D);
            if (value <= 0.0D) {
                continue;
            }
            source.sendSuccess(() -> Component.literal("  " + category.name() + ": " + format(value)), false);
        }
        return (int) Math.min(Integer.MAX_VALUE, result.total());
    }

    private static int showLeaderboard(CommandSourceStack source, int count) {
        List<LeaderboardEntry> top = MinecraftWealthModNeoForge.getInstance().leaderboard().top(count);
        if (top.isEmpty()) {
            source.sendSuccess(() -> Component.literal("The leaderboard is empty."), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal("=== Wealth Leaderboard ==="), false);
        for (int i = 0; i < top.size(); i++) {
            LeaderboardEntry entry = top.get(i);
            int rank = i + 1;
            source.sendSuccess(() -> Component.literal("#" + rank + " " + entry.playerName() + " - " + format(entry.wealth())), false);
        }
        return top.size();
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        try {
            int count = MinecraftWealthModNeoForge.getInstance().configManager().reload();
            source.sendSuccess(() -> Component.literal("Price configuration reloaded (" + count + " entries)."), true);
            return count;
        } catch (IOException e) {
            MinecraftWealthModNeoForge.LOGGER.error("Failed to reload prices.json", e);
            source.sendFailure(Component.literal("Failed to reload price configuration, see console."));
            return 0;
        }
    }

    private static int compare(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer self)) {
            source.sendFailure(Component.literal("Only players can compare wealth."));
            return 0;
        }
        if (!RATE_LIMITER.tryAcquire(self.getUUID(), "compare", GRAPH_COOLDOWN_MS)) {
            source.sendFailure(Component.literal("Please wait a moment before using this command again."));
            return 0;
        }

        String targetName = StringArgumentType.getString(ctx, "player");
        if (targetName.equalsIgnoreCase(self.getGameProfile().getName())) {
            source.sendFailure(Component.literal("Pick someone else to compare with."));
            return 0;
        }

        WealthResult selfResult = MinecraftWealthModNeoForge.getInstance().wealthCache().getOrCompute(self);
        MinecraftWealthModNeoForge.getInstance().leaderboard().update(selfResult.playerId(), selfResult.playerName(), selfResult.total());

        ServerPlayer onlineTarget = source.getServer().getPlayerList().getPlayerByName(targetName);
        double otherTotal;
        String otherName;
        boolean online;
        if (onlineTarget != null) {
            WealthResult targetResult = MinecraftWealthModNeoForge.getInstance().wealthCache().getOrCompute(onlineTarget);
            MinecraftWealthModNeoForge.getInstance().leaderboard().update(targetResult.playerId(), targetResult.playerName(), targetResult.total());
            otherTotal = targetResult.total();
            otherName = targetResult.playerName();
            online = true;
        } else {
            LeaderboardEntry cached = MinecraftWealthModNeoForge.getInstance().leaderboard().findByName(targetName);
            if (cached == null) {
                source.sendFailure(Component.literal("No known wealth data for '" + targetName + "'."));
                return 0;
            }
            otherTotal = cached.wealth();
            otherName = cached.playerName();
            online = false;
        }

        double diff = selfResult.total() - otherTotal;
        source.sendSuccess(() -> Component.literal(selfResult.playerName() + ": " + format(selfResult.total())), false);
        source.sendSuccess(() -> Component.literal(otherName + ": " + format(otherTotal) + (online ? "" : " (offline, last known)")), false);
        if (diff > 0) {
            source.sendSuccess(() -> Component.literal("You are richer by " + format(diff)), false);
        } else if (diff < 0) {
            source.sendSuccess(() -> Component.literal("You are poorer by " + format(-diff)), false);
        } else {
            source.sendSuccess(() -> Component.literal("You're exactly even."), false);
        }
        return 1;
    }

    private static int pay(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer sender)) {
            source.sendFailure(Component.literal("Only players can pay other players."));
            return 0;
        }
        String targetName = StringArgumentType.getString(ctx, "player");
        double amount = DoubleArgumentType.getDouble(ctx, "amount");

        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            source.sendFailure(Component.literal("Player '" + targetName + "' is not online."));
            return 0;
        }
        if (target.getUUID().equals(sender.getUUID())) {
            source.sendFailure(Component.literal("You can't pay yourself."));
            return 0;
        }

        boolean ok = MinecraftWealthModNeoForge.getInstance().economy().transfer(sender.getUUID(), target.getUUID(), amount);
        if (!ok) {
            source.sendFailure(Component.literal("Insufficient bank balance."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("You paid " + format(amount) + " to " + target.getGameProfile().getName() + "."), false);
        target.sendSystemMessage(Component.literal("You received " + format(amount) + " from " + sender.getGameProfile().getName() + "."));
        return 1;
    }

    private static int economyGive(CommandSourceStack source, ServerPlayer target, double amount) {
        double newBalance = MinecraftWealthModNeoForge.getInstance().economy().deposit(target.getUUID(), amount);
        source.sendSuccess(() -> Component.literal("Gave " + format(amount) + " to " + target.getGameProfile().getName() + " (new balance: " + format(newBalance) + ")."), true);
        return 1;
    }

    private static int economyTake(CommandSourceStack source, ServerPlayer target, double amount) {
        boolean ok = MinecraftWealthModNeoForge.getInstance().economy().withdraw(target.getUUID(), amount);
        if (!ok) {
            source.sendFailure(Component.literal(target.getGameProfile().getName() + " does not have enough bank balance for that."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Took " + format(amount) + " from " + target.getGameProfile().getName() + "."), true);
        return 1;
    }

    private static int economySet(CommandSourceStack source, ServerPlayer target, double amount) {
        MinecraftWealthModNeoForge.getInstance().economy().setBalance(target.getUUID(), amount);
        source.sendSuccess(() -> Component.literal("Set " + target.getGameProfile().getName() + "'s bank balance to " + format(amount) + "."), true);
        return 1;
    }

    private static int discordTest(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        var discord = MinecraftWealthModNeoForge.getInstance().discordService();
        if (discord == null || !discord.sendTestMessage()) {
            source.sendFailure(Component.literal("Discord webhook is not configured. Edit config/minecraftwealth/discord.json."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Test message sent. Check your Discord channel."), false);
        return 1;
    }

    private static String format(double value) {
        return "$" + String.format(Locale.ROOT, "%,.2f", value);
    }
}