package com.mcwealth.mod.command;

import com.google.gson.Gson;
import com.mcwealth.mod.MinecraftWealthModNeoForge;
import com.mcwealth.mod.economy.WealthCategory;
import com.mcwealth.mod.economy.WealthResult;
import com.mcwealth.mod.network.ChartData;
import com.mcwealth.mod.network.CompareData;
import com.mcwealth.mod.network.ComparePayload;
import com.mcwealth.mod.network.ForbesData;
import com.mcwealth.mod.network.ForbesPayload;
import com.mcwealth.mod.network.ModNetworking;
import com.mcwealth.mod.network.WealthChartsPayload;
import com.mcwealth.mod.storage.HistoryPoint;
import com.mcwealth.mod.storage.LeaderboardEntry;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public final class ModCommands {

    private static final int DEFAULT_FORBES_SIZE = 50;
    private static final long GRAPH_COOLDOWN_MS = 2000;
    private static final long FORBES_COOLDOWN_MS = 2000;
    private static final long COMPARE_COOLDOWN_MS = 2000;
    private static final Gson GSON = new Gson();
    private static final RateLimiter RATE_LIMITER = new RateLimiter();

    private ModCommands() {
    }

    public static void forgetPlayer(UUID playerId) {
        RATE_LIMITER.forget(playerId);
    }

    private static CommandConfig cfg() {
        return MinecraftWealthModNeoForge.getInstance().commandConfig();
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("wealth")
                .requires(source -> cfg().anyWealthSubcommandEnabled())
                .executes(ctx -> showWealth(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .requires(source -> cfg().wealth())
                        .executes(ctx -> showWealth(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))
                .then(Commands.literal("reload")
                        .requires(source -> source.hasPermission(2) && cfg().wealthReload())
                        .executes(ModCommands::reload))
                .then(Commands.literal("graph")
                        .requires(source -> cfg().wealthGraph())
                        .executes(ctx -> sendCharts(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> sendCharts(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("compare")
                        .requires(source -> cfg().wealthCompare())
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(ModCommands::suggestPlayerNames)
                                .executes(ModCommands::compare)))
                .then(Commands.literal("pay")
                        .requires(source -> cfg().wealthPay())
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(ModCommands::suggestOnlinePlayerNames)
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01))
                                        .executes(ModCommands::pay))))
                .then(Commands.literal("economy")
                        .requires(source -> source.hasPermission(2) && cfg().wealthEconomy())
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
                        .requires(source -> source.hasPermission(2) && cfg().wealthDiscord())
                        .then(Commands.literal("test")
                                .executes(ModCommands::discordTest))));

        dispatcher.register(Commands.literal("forbes")
                .requires(source -> cfg().forbes())
                .executes(ctx -> showLeaderboard(ctx.getSource(), DEFAULT_FORBES_SIZE))
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 100))
                        .executes(ctx -> showLeaderboard(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "count")))));
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayerNames(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        List<String> names = new ArrayList<>();
        ctx.getSource().getServer().getPlayerList().getPlayers()
                .forEach(p -> names.add(p.getGameProfile().getName()));
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestPlayerNames(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        List<String> names = new ArrayList<>();
        ctx.getSource().getServer().getPlayerList().getPlayers()
                .forEach(p -> names.add(p.getGameProfile().getName()));
        var leaderboard = MinecraftWealthModNeoForge.getInstance().leaderboard();
        if (leaderboard != null) {
            leaderboard.top(100).forEach(e -> names.add(e.playerName()));
        }
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static int showWealth(CommandSourceStack source, ServerPlayer target) {
        if (!cfg().wealth()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        WealthResult result = MinecraftWealthModNeoForge.getInstance().autoUpdateService().recalculate(target);

        boolean self = source.getEntity() instanceof ServerPlayer requester && requester.getUUID().equals(target.getUUID());
        if (self) {
            source.sendSuccess(() -> Component.translatable("command.minecraftwealth.wealth.self", format(result.total())), false);
        } else {
            source.sendSuccess(() -> Component.translatable("command.minecraftwealth.wealth.other",
                    target.getGameProfile().getName(), format(result.total())), false);
        }

        source.sendSuccess(() -> Component.translatable("command.minecraftwealth.wealth.breakdown.header"), false);
        for (WealthCategory category : WealthCategory.values()) {
            double value = result.byCategory().getOrDefault(category, 0.0D);
            if (value <= 0.0D) {
                continue;
            }
            source.sendSuccess(() -> Component.translatable("command.minecraftwealth.wealth.breakdown.line",
                    Component.translatable(category.translationKey()), format(value)), false);
        }
        return (int) Math.min(Integer.MAX_VALUE, result.total());
    }

    private static int showLeaderboard(CommandSourceStack source, int count) {
        if (!cfg().forbes()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        List<LeaderboardEntry> top = MinecraftWealthModNeoForge.getInstance().leaderboard().top(count);
        if (top.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("command.minecraftwealth.forbes.empty"), false);
            return 0;
        }

        if (source.getEntity() instanceof ServerPlayer player) {
            if (!RATE_LIMITER.tryAcquire(player.getUUID(), "forbes", FORBES_COOLDOWN_MS)) {
                source.sendFailure(Component.translatable("command.minecraftwealth.ratelimited"));
                return 0;
            }
            if (ModNetworking.canSend(player, ForbesPayload.TYPE)) {
                List<ForbesData.Entry> entries = new ArrayList<>(top.size());
                for (int i = 0; i < top.size(); i++) {
                    LeaderboardEntry entry = top.get(i);
                    entries.add(new ForbesData.Entry(i + 1, entry.playerName(), entry.wealth()));
                }
                ModNetworking.sendIfSupported(player, new ForbesPayload(GSON.toJson(new ForbesData(entries))));
                return top.size();
            }
        }

        source.sendSuccess(() -> Component.translatable("command.minecraftwealth.forbes.header"), false);
        for (int i = 0; i < top.size(); i++) {
            LeaderboardEntry entry = top.get(i);
            int rank = i + 1;
            source.sendSuccess(() -> Component.translatable("command.minecraftwealth.forbes.line",
                    rank, entry.playerName(), format(entry.wealth())), false);
        }
        return top.size();
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!cfg().wealthReload()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        MinecraftWealthModNeoForge mod = MinecraftWealthModNeoForge.getInstance();
        try {
            int count = mod.configManager().reload();
            source.sendSuccess(() -> Component.translatable("command.minecraftwealth.reload.success", count), true);
            mod.onPricesReloaded(source.getServer());
            return count;
        } catch (IOException e) {
            MinecraftWealthModNeoForge.LOGGER.error("Failed to reload prices.json", e);
            source.sendFailure(Component.translatable("command.minecraftwealth.reload.error"));
            return 0;
        }
    }

    private static int sendCharts(CommandSourceStack source, ServerPlayer target) {
        if (!cfg().wealthGraph()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!(source.getEntity() instanceof ServerPlayer requester)) {
            source.sendFailure(Component.translatable("command.minecraftwealth.graph.players_only"));
            return 0;
        }
        if (!RATE_LIMITER.tryAcquire(requester.getUUID(), "graph", GRAPH_COOLDOWN_MS)) {
            source.sendFailure(Component.translatable("command.minecraftwealth.ratelimited"));
            return 0;
        }

        MinecraftWealthModNeoForge mod = MinecraftWealthModNeoForge.getInstance();
        WealthResult result = mod.autoUpdateService().recalculate(target);

        if (!ModNetworking.canSend(requester, WealthChartsPayload.TYPE)) {
            return showWealth(source, target);
        }

        List<HistoryPoint> historyPoints = mod.history().get(target.getUUID());
        if (historyPoints.isEmpty()) {
            int rank = mod.leaderboard().rankOf(target.getUUID());
            mod.history().record(result, rank);
            historyPoints = mod.history().get(target.getUUID());
        }

        Map<String, Double> byCategory = categoriesToMap(result);
        List<ChartData.ItemEntry> topItems = result.topItems().stream()
                .map(item -> new ChartData.ItemEntry(item.itemId(), item.value()))
                .collect(Collectors.toList());
        List<ChartData.HistoryEntry> history = historyPoints.stream()
                .map(p -> new ChartData.HistoryEntry(p.timestampMillis(), p.total(), p.rank()))
                .collect(Collectors.toList());

        ChartData data = new ChartData(result.playerName(), result.total(), byCategory, topItems, history);
        ModNetworking.sendIfSupported(requester, new WealthChartsPayload(GSON.toJson(data)));
        return 1;
    }

    private static int compare(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!cfg().wealthCompare()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!(source.getEntity() instanceof ServerPlayer self)) {
            source.sendFailure(Component.translatable("command.minecraftwealth.compare.players_only"));
            return 0;
        }
        if (!RATE_LIMITER.tryAcquire(self.getUUID(), "compare", COMPARE_COOLDOWN_MS)) {
            source.sendFailure(Component.translatable("command.minecraftwealth.ratelimited"));
            return 0;
        }

        String targetName = StringArgumentType.getString(ctx, "player");
        if (targetName.equalsIgnoreCase(self.getGameProfile().getName())) {
            source.sendFailure(Component.translatable("command.minecraftwealth.compare.self"));
            return 0;
        }

        MinecraftWealthModNeoForge mod = MinecraftWealthModNeoForge.getInstance();
        WealthResult selfResult = mod.autoUpdateService().recalculate(self);
        Map<String, Double> selfByCategory = categoriesToMap(selfResult);

        ServerPlayer onlineTarget = source.getServer().getPlayerList().getPlayerByName(targetName);
        CompareData data;
        if (onlineTarget != null) {
            WealthResult targetResult = mod.autoUpdateService().recalculate(onlineTarget);
            data = new CompareData(selfResult.playerName(), selfResult.total(), selfByCategory,
                    targetResult.playerName(), targetResult.total(), categoriesToMap(targetResult), true);
        } else {
            LeaderboardEntry cached = mod.leaderboard().findByName(targetName);
            if (cached == null) {
                source.sendFailure(Component.translatable("command.minecraftwealth.compare.not_found", targetName));
                return 0;
            }
            data = new CompareData(selfResult.playerName(), selfResult.total(), selfByCategory,
                    cached.playerName(), cached.wealth(), Map.of(), false);
        }

        if (ModNetworking.canSend(self, ComparePayload.TYPE)) {
            ModNetworking.sendIfSupported(self, new ComparePayload(GSON.toJson(data)));
            return 1;
        }

        double diff = data.selfTotal() - data.otherTotal();
        source.sendSuccess(() -> Component.literal(data.selfName() + ": " + format(data.selfTotal())), false);
        source.sendSuccess(() -> Component.literal(data.otherName() + ": " + format(data.otherTotal()))
                .append(data.otherOnline() ? Component.empty() : Component.literal(" ").append(Component.translatable("text.minecraftwealth.compare.offline"))), false);
        if (diff > 0) {
            source.sendSuccess(() -> Component.translatable("text.minecraftwealth.compare.richer", formatPlain(diff)), false);
        } else if (diff < 0) {
            source.sendSuccess(() -> Component.translatable("text.minecraftwealth.compare.poorer", formatPlain(-diff)), false);
        } else {
            source.sendSuccess(() -> Component.translatable("text.minecraftwealth.compare.equal"), false);
        }
        return 1;
    }

    private static Map<String, Double> categoriesToMap(WealthResult result) {
        Map<String, Double> map = new LinkedHashMap<>();
        for (WealthCategory category : WealthCategory.values()) {
            map.put(category.name(), result.byCategory().getOrDefault(category, 0.0D));
        }
        return map;
    }

    private static int pay(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!cfg().wealthPay()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!(source.getEntity() instanceof ServerPlayer sender)) {
            source.sendFailure(Component.translatable("command.minecraftwealth.pay.players_only"));
            return 0;
        }
        String targetName = StringArgumentType.getString(ctx, "player");
        double amount = DoubleArgumentType.getDouble(ctx, "amount");
        if (!Double.isFinite(amount) || amount <= 0.0D) {
            source.sendFailure(Component.translatable("command.minecraftwealth.economy.invalid_amount"));
            return 0;
        }

        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            source.sendFailure(Component.translatable("command.minecraftwealth.pay.not_found", targetName));
            return 0;
        }
        if (target.getUUID().equals(sender.getUUID())) {
            source.sendFailure(Component.translatable("command.minecraftwealth.pay.self"));
            return 0;
        }

        MinecraftWealthModNeoForge mod = MinecraftWealthModNeoForge.getInstance();
        boolean ok = mod.economy().transfer(sender.getUUID(), target.getUUID(), amount);
        if (!ok) {
            source.sendFailure(Component.translatable("command.minecraftwealth.pay.insufficient"));
            return 0;
        }
        mod.refreshPlayerWealth(sender);
        mod.refreshPlayerWealth(target);
        source.sendSuccess(() -> Component.translatable("command.minecraftwealth.pay.success", format(amount), target.getGameProfile().getName()), false);
        target.sendSystemMessage(Component.translatable("command.minecraftwealth.pay.received", format(amount), sender.getGameProfile().getName()));
        return 1;
    }

    private static int economyGive(CommandSourceStack source, ServerPlayer target, double amount) {
        if (!cfg().wealthEconomy()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!Double.isFinite(amount) || amount < 0.0D) {
            source.sendFailure(Component.translatable("command.minecraftwealth.economy.invalid_amount"));
            return 0;
        }
        MinecraftWealthModNeoForge mod = MinecraftWealthModNeoForge.getInstance();
        double newBalance = mod.economy().deposit(target.getUUID(), amount);
        mod.refreshPlayerWealth(target);
        source.sendSuccess(() -> Component.translatable("command.minecraftwealth.economy.give", format(amount), target.getGameProfile().getName(), format(newBalance)), true);
        return 1;
    }

    private static int economyTake(CommandSourceStack source, ServerPlayer target, double amount) {
        if (!cfg().wealthEconomy()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!Double.isFinite(amount) || amount < 0.0D) {
            source.sendFailure(Component.translatable("command.minecraftwealth.economy.invalid_amount"));
            return 0;
        }
        MinecraftWealthModNeoForge mod = MinecraftWealthModNeoForge.getInstance();
        boolean ok = mod.economy().withdraw(target.getUUID(), amount);
        if (!ok) {
            source.sendFailure(Component.translatable("command.minecraftwealth.economy.insufficient", target.getGameProfile().getName()));
            return 0;
        }
        mod.refreshPlayerWealth(target);
        source.sendSuccess(() -> Component.translatable("command.minecraftwealth.economy.take", format(amount), target.getGameProfile().getName()), true);
        return 1;
    }

    private static int economySet(CommandSourceStack source, ServerPlayer target, double amount) {
        if (!cfg().wealthEconomy()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!Double.isFinite(amount) || amount < 0.0D) {
            source.sendFailure(Component.translatable("command.minecraftwealth.economy.invalid_amount"));
            return 0;
        }
        MinecraftWealthModNeoForge mod = MinecraftWealthModNeoForge.getInstance();
        mod.economy().setBalance(target.getUUID(), amount);
        mod.refreshPlayerWealth(target);
        source.sendSuccess(() -> Component.translatable("command.minecraftwealth.economy.set", target.getGameProfile().getName(), format(amount)), true);
        return 1;
    }

    private static int discordTest(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!cfg().wealthDiscord()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        var discord = MinecraftWealthModNeoForge.getInstance().discordService();
        if (discord == null || !discord.sendTestMessage()) {
            source.sendFailure(Component.translatable("command.minecraftwealth.discord.not_configured"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.minecraftwealth.discord.test_sent"), false);
        return 1;
    }

    private static String format(double value) {
        return "$" + formatPlain(value);
    }

    private static String formatPlain(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }
}
