package com.mcwealth.mod.command;

import com.google.gson.Gson;
import com.mcwealth.mod.MinecraftWealthMod;
import com.mcwealth.mod.economy.WealthCategory;
import com.mcwealth.mod.economy.WealthResult;
import com.mcwealth.mod.network.ChartData;
import com.mcwealth.mod.network.CompareData;
import com.mcwealth.mod.network.ComparePayload;
import com.mcwealth.mod.network.ForbesData;
import com.mcwealth.mod.network.ForbesPayload;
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
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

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

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
    }

    public static void forgetPlayer(UUID playerId) {
        RATE_LIMITER.forget(playerId);
    }

    private static CommandConfig cfg() {
        return MinecraftWealthMod.getInstance().commandConfig();
    }

    private static void registerCommands(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("wealth")
                .requires(source -> cfg().anyWealthSubcommandEnabled())
                .executes(ctx -> showWealth(ctx.getSource(), ctx.getSource().getPlayerOrThrow()))
                .then(CommandManager.argument("player", EntityArgumentType.player())
                        .requires(source -> cfg().wealth())
                        .executes(ctx -> showWealth(ctx.getSource(), EntityArgumentType.getPlayer(ctx, "player"))))
                .then(CommandManager.literal("reload")
                        .requires(source -> source.hasPermissionLevel(2) && cfg().wealthReload())
                        .executes(ModCommands::reload))
                .then(CommandManager.literal("graph")
                        .requires(source -> cfg().wealthGraph())
                        .executes(ctx -> sendCharts(ctx.getSource(), ctx.getSource().getPlayerOrThrow()))
                        .then(CommandManager.argument("player", EntityArgumentType.player())
                                .executes(ctx -> sendCharts(ctx.getSource(), EntityArgumentType.getPlayer(ctx, "player")))))
                .then(CommandManager.literal("compare")
                        .requires(source -> cfg().wealthCompare())
                        .then(CommandManager.argument("player", StringArgumentType.word())
                                .suggests(ModCommands::suggestPlayerNames)
                                .executes(ModCommands::compare)))
                .then(CommandManager.literal("pay")
                        .requires(source -> cfg().wealthPay())
                        .then(CommandManager.argument("player", StringArgumentType.word())
                                .suggests(ModCommands::suggestOnlinePlayerNames)
                                .then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0.01))
                                        .executes(ModCommands::pay))))
                .then(CommandManager.literal("economy")
                        .requires(source -> source.hasPermissionLevel(2) && cfg().wealthEconomy())
                        .then(CommandManager.literal("give")
                                .then(CommandManager.argument("player", EntityArgumentType.player())
                                        .then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0))
                                                .executes(ctx -> economyGive(ctx.getSource(),
                                                        EntityArgumentType.getPlayer(ctx, "player"),
                                                        DoubleArgumentType.getDouble(ctx, "amount"))))))
                        .then(CommandManager.literal("take")
                                .then(CommandManager.argument("player", EntityArgumentType.player())
                                        .then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0))
                                                .executes(ctx -> economyTake(ctx.getSource(),
                                                        EntityArgumentType.getPlayer(ctx, "player"),
                                                        DoubleArgumentType.getDouble(ctx, "amount"))))))
                        .then(CommandManager.literal("set")
                                .then(CommandManager.argument("player", EntityArgumentType.player())
                                        .then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0))
                                                .executes(ctx -> economySet(ctx.getSource(),
                                                        EntityArgumentType.getPlayer(ctx, "player"),
                                                        DoubleArgumentType.getDouble(ctx, "amount")))))))
                .then(CommandManager.literal("discord")
                        .requires(source -> source.hasPermissionLevel(2) && cfg().wealthDiscord())
                        .then(CommandManager.literal("test")
                                .executes(ModCommands::discordTest))));

        dispatcher.register(CommandManager.literal("forbes")
                .requires(source -> cfg().forbes())
                .executes(ctx -> showLeaderboard(ctx.getSource(), DEFAULT_FORBES_SIZE))
                .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                        .executes(ctx -> showLeaderboard(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "count")))));
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayerNames(
            CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        List<String> names = new ArrayList<>();
        ctx.getSource().getServer().getPlayerManager().getPlayerList()
                .forEach(p -> names.add(p.getGameProfile().getName()));
        return CommandSource.suggestMatching(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestPlayerNames(
            CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        List<String> names = new ArrayList<>();
        ctx.getSource().getServer().getPlayerManager().getPlayerList()
                .forEach(p -> names.add(p.getGameProfile().getName()));
        var leaderboard = MinecraftWealthMod.getInstance().leaderboard();
        if (leaderboard != null) {
            leaderboard.top(100).forEach(e -> names.add(e.playerName()));
        }
        return CommandSource.suggestMatching(names, builder);
    }

    private static int showWealth(ServerCommandSource source, ServerPlayerEntity target) {
        if (!cfg().wealth()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        WealthResult result = mod.autoUpdateService().recalculate(target);

        boolean self = source.getEntity() instanceof ServerPlayerEntity requester && requester.getUuid().equals(target.getUuid());
        String headerKey = self ? "command.minecraftwealth.wealth.self" : "command.minecraftwealth.wealth.other";
        Object[] headerArgs = self
                ? new Object[]{format(result.total())}
                : new Object[]{target.getGameProfile().getName(), format(result.total())};
        source.sendFeedback(() -> Text.translatable(headerKey, headerArgs), false);

        source.sendFeedback(() -> Text.translatable("command.minecraftwealth.wealth.breakdown.header"), false);
        for (WealthCategory category : WealthCategory.values()) {
            double value = result.byCategory().getOrDefault(category, 0.0D);
            if (value <= 0.0D) {
                continue;
            }
            source.sendFeedback(() -> Text.translatable("command.minecraftwealth.wealth.breakdown.line",
                    Text.translatable(category.translationKey()), format(value)), false);
        }
        return (int) Math.min(Integer.MAX_VALUE, result.total());
    }

    private static int showLeaderboard(ServerCommandSource source, int count) {
        if (!cfg().forbes()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        List<LeaderboardEntry> top = MinecraftWealthMod.getInstance().leaderboard().top(count);
        if (top.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("command.minecraftwealth.forbes.empty"), false);
            return 0;
        }

        if (source.getEntity() instanceof ServerPlayerEntity player) {
            if (!RATE_LIMITER.tryAcquire(player.getUuid(), "forbes", FORBES_COOLDOWN_MS)) {
                source.sendError(Text.translatable("command.minecraftwealth.ratelimited"));
                return 0;
            }
            if (ServerPlayNetworking.canSend(player, ForbesPayload.ID)) {
                List<ForbesData.Entry> entries = new ArrayList<>(top.size());
                for (int i = 0; i < top.size(); i++) {
                    LeaderboardEntry entry = top.get(i);
                    entries.add(new ForbesData.Entry(i + 1, entry.playerName(), entry.wealth()));
                }
                ServerPlayNetworking.send(player, new ForbesPayload(GSON.toJson(new ForbesData(entries))));
                return top.size();
            }
        }

        source.sendFeedback(() -> Text.translatable("command.minecraftwealth.forbes.header"), false);
        for (int i = 0; i < top.size(); i++) {
            LeaderboardEntry entry = top.get(i);
            int rank = i + 1;
            source.sendFeedback(() -> Text.translatable("command.minecraftwealth.forbes.line",
                    rank, entry.playerName(), format(entry.wealth())), false);
        }
        return top.size();
    }

    private static int reload(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        if (!cfg().wealthReload()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        try {
            int count = mod.configManager().reload();
            source.sendFeedback(() -> Text.translatable("command.minecraftwealth.reload.success", count), true);
            mod.onPricesReloaded(source.getServer());
            return count;
        } catch (IOException e) {
            MinecraftWealthMod.LOGGER.error("Failed to reload prices.json", e);
            source.sendError(Text.translatable("command.minecraftwealth.reload.error"));
            return 0;
        }
    }

    private static int sendCharts(ServerCommandSource source, ServerPlayerEntity target) {
        if (!cfg().wealthGraph()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!(source.getEntity() instanceof ServerPlayerEntity requester)) {
            source.sendError(Text.translatable("command.minecraftwealth.graph.players_only"));
            return 0;
        }
        if (!RATE_LIMITER.tryAcquire(requester.getUuid(), "graph", GRAPH_COOLDOWN_MS)) {
            source.sendError(Text.translatable("command.minecraftwealth.ratelimited"));
            return 0;
        }

        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        WealthResult result = mod.autoUpdateService().recalculate(target);

        if (!ServerPlayNetworking.canSend(requester, WealthChartsPayload.ID)) {
            return showWealth(source, target);
        }

        List<HistoryPoint> historyPoints = mod.history().get(target.getUuid());
        if (historyPoints.isEmpty()) {
            int rank = mod.leaderboard().rankOf(target.getUuid());
            mod.history().record(result, rank);
            historyPoints = mod.history().get(target.getUuid());
        }

        Map<String, Double> byCategory = categoriesToMap(result);

        List<ChartData.ItemEntry> topItems = result.topItems().stream()
                .map(item -> new ChartData.ItemEntry(item.itemId(), item.value()))
                .collect(Collectors.toList());

        List<ChartData.HistoryEntry> history = historyPoints.stream()
                .map(p -> new ChartData.HistoryEntry(p.timestampMillis(), p.total(), p.rank()))
                .collect(Collectors.toList());

        ChartData data = new ChartData(result.playerName(), result.total(), byCategory, topItems, history);
        ServerPlayNetworking.send(requester, new WealthChartsPayload(GSON.toJson(data)));
        return 1;
    }

    private static int compare(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        if (!cfg().wealthCompare()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!(source.getEntity() instanceof ServerPlayerEntity self)) {
            source.sendError(Text.translatable("command.minecraftwealth.compare.players_only"));
            return 0;
        }
        if (!RATE_LIMITER.tryAcquire(self.getUuid(), "compare", COMPARE_COOLDOWN_MS)) {
            source.sendError(Text.translatable("command.minecraftwealth.ratelimited"));
            return 0;
        }

        String targetName = StringArgumentType.getString(ctx, "player");
        if (targetName.equalsIgnoreCase(self.getGameProfile().getName())) {
            source.sendError(Text.translatable("command.minecraftwealth.compare.self"));
            return 0;
        }

        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        WealthResult selfResult = mod.autoUpdateService().recalculate(self);
        Map<String, Double> selfByCategory = categoriesToMap(selfResult);

        ServerPlayerEntity onlineTarget = source.getServer().getPlayerManager().getPlayer(targetName);
        CompareData data;
        if (onlineTarget != null) {
            WealthResult targetResult = mod.autoUpdateService().recalculate(onlineTarget);
            data = new CompareData(selfResult.playerName(), selfResult.total(), selfByCategory,
                    targetResult.playerName(), targetResult.total(), categoriesToMap(targetResult), true);
        } else {
            LeaderboardEntry cached = mod.leaderboard().findByName(targetName);
            if (cached == null) {
                source.sendError(Text.translatable("command.minecraftwealth.compare.not_found", targetName));
                return 0;
            }
            data = new CompareData(selfResult.playerName(), selfResult.total(), selfByCategory,
                    cached.playerName(), cached.wealth(), Map.of(), false);
        }

        if (ServerPlayNetworking.canSend(self, ComparePayload.ID)) {
            ServerPlayNetworking.send(self, new ComparePayload(GSON.toJson(data)));
            return 1;
        }

        double diff = data.selfTotal() - data.otherTotal();
        source.sendFeedback(() -> Text.literal(data.selfName() + ": " + format(data.selfTotal())), false);
        source.sendFeedback(() -> Text.literal(data.otherName() + ": " + format(data.otherTotal()))
                .append(data.otherOnline() ? Text.empty() : Text.literal(" ").append(Text.translatable("text.minecraftwealth.compare.offline"))), false);
        if (diff > 0) {
            source.sendFeedback(() -> Text.translatable("text.minecraftwealth.compare.richer", formatPlain(diff)), false);
        } else if (diff < 0) {
            source.sendFeedback(() -> Text.translatable("text.minecraftwealth.compare.poorer", formatPlain(-diff)), false);
        } else {
            source.sendFeedback(() -> Text.translatable("text.minecraftwealth.compare.equal"), false);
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

    private static int pay(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        if (!cfg().wealthPay()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!(source.getEntity() instanceof ServerPlayerEntity sender)) {
            source.sendError(Text.translatable("command.minecraftwealth.pay.players_only"));
            return 0;
        }
        String targetName = StringArgumentType.getString(ctx, "player");
        double amount = DoubleArgumentType.getDouble(ctx, "amount");
        if (!Double.isFinite(amount) || amount <= 0.0D) {
            source.sendError(Text.translatable("command.minecraftwealth.economy.invalid_amount"));
            return 0;
        }

        ServerPlayerEntity target = source.getServer().getPlayerManager().getPlayer(targetName);
        if (target == null) {
            source.sendError(Text.translatable("command.minecraftwealth.pay.not_found", targetName));
            return 0;
        }
        if (target.getUuid().equals(sender.getUuid())) {
            source.sendError(Text.translatable("command.minecraftwealth.pay.self"));
            return 0;
        }

        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        boolean ok = mod.economy().transfer(sender.getUuid(), target.getUuid(), amount);
        if (!ok) {
            source.sendError(Text.translatable("command.minecraftwealth.pay.insufficient"));
            return 0;
        }
        mod.refreshPlayerWealth(sender);
        mod.refreshPlayerWealth(target);
        source.sendFeedback(() -> Text.translatable("command.minecraftwealth.pay.success", format(amount), target.getGameProfile().getName()), false);
        target.sendMessage(Text.translatable("command.minecraftwealth.pay.received", format(amount), sender.getGameProfile().getName()));
        return 1;
    }

    private static int economyGive(ServerCommandSource source, ServerPlayerEntity target, double amount) {
        if (!cfg().wealthEconomy()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!Double.isFinite(amount) || amount < 0.0D) {
            source.sendError(Text.translatable("command.minecraftwealth.economy.invalid_amount"));
            return 0;
        }
        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        double newBalance = mod.economy().deposit(target.getUuid(), amount);
        mod.refreshPlayerWealth(target);
        source.sendFeedback(() -> Text.translatable("command.minecraftwealth.economy.give", format(amount), target.getGameProfile().getName(), format(newBalance)), true);
        return 1;
    }

    private static int economyTake(ServerCommandSource source, ServerPlayerEntity target, double amount) {
        if (!cfg().wealthEconomy()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!Double.isFinite(amount) || amount < 0.0D) {
            source.sendError(Text.translatable("command.minecraftwealth.economy.invalid_amount"));
            return 0;
        }
        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        boolean ok = mod.economy().withdraw(target.getUuid(), amount);
        if (!ok) {
            source.sendError(Text.translatable("command.minecraftwealth.economy.insufficient", target.getGameProfile().getName()));
            return 0;
        }
        mod.refreshPlayerWealth(target);
        source.sendFeedback(() -> Text.translatable("command.minecraftwealth.economy.take", format(amount), target.getGameProfile().getName()), true);
        return 1;
    }

    private static int economySet(ServerCommandSource source, ServerPlayerEntity target, double amount) {
        if (!cfg().wealthEconomy()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        if (!Double.isFinite(amount) || amount < 0.0D) {
            source.sendError(Text.translatable("command.minecraftwealth.economy.invalid_amount"));
            return 0;
        }
        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        mod.economy().setBalance(target.getUuid(), amount);
        mod.refreshPlayerWealth(target);
        source.sendFeedback(() -> Text.translatable("command.minecraftwealth.economy.set", target.getGameProfile().getName(), format(amount)), true);
        return 1;
    }

    private static int discordTest(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        if (!cfg().wealthDiscord()) {
            source.sendError(Text.translatable("command.minecraftwealth.disabled"));
            return 0;
        }
        var discord = MinecraftWealthMod.getInstance().discordService();
        if (discord == null || !discord.sendTestMessage()) {
            source.sendError(Text.translatable("command.minecraftwealth.discord.not_configured"));
            return 0;
        }
        source.sendFeedback(() -> Text.translatable("command.minecraftwealth.discord.test_sent"), false);
        return 1;
    }

    private static String format(double value) {
        return "$" + formatPlain(value);
    }

    private static String formatPlain(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }
}
