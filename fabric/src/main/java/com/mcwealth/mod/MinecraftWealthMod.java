package com.mcwealth.mod;

import com.google.gson.Gson;
import com.mcwealth.mod.advancement.ModAdvancements;
import com.mcwealth.mod.command.CommandConfig;
import com.mcwealth.mod.command.CommandConfigLoader;
import com.mcwealth.mod.command.ModCommands;
import com.mcwealth.mod.config.ConfigManager;
import com.mcwealth.mod.discord.DiscordWebhookConfig;
import com.mcwealth.mod.discord.DiscordWebhookConfigLoader;
import com.mcwealth.mod.discord.DiscordWebhookService;
import com.mcwealth.mod.economy.PriceRegistry;
import com.mcwealth.mod.economy.WealthCache;
import com.mcwealth.mod.economy.WealthCalculator;
import com.mcwealth.mod.network.ComparePayload;
import com.mcwealth.mod.network.ForbesPayload;
import com.mcwealth.mod.network.PriceTableData;
import com.mcwealth.mod.network.PriceTablePayload;
import com.mcwealth.mod.network.WealthChartsPayload;
import com.mcwealth.mod.network.WealthHudPayload;
import com.mcwealth.mod.schedule.AutoUpdateService;
import com.mcwealth.mod.storage.EconomyService;
import com.mcwealth.mod.storage.LeaderboardService;
import com.mcwealth.mod.storage.WealthHistoryService;
import com.mcwealth.mod.web.WebDashboardConfig;
import com.mcwealth.mod.web.WebDashboardConfigLoader;
import com.mcwealth.mod.web.WebDashboardServer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.WorldSavePath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;

public final class MinecraftWealthMod implements ModInitializer {

    public static final String MOD_ID = "minecraftwealth";
    public static final Logger LOGGER = LoggerFactory.getLogger("Minecraft Wealth");

    private static final Gson GSON = new Gson();
    private static MinecraftWealthMod instance;

    private final PriceRegistry priceRegistry = new PriceRegistry();
    private ConfigManager configManager;
    private volatile CommandConfig commandConfig = CommandConfig.defaults();
    private WealthCalculator wealthCalculator;
    private WealthCache wealthCache;
    private LeaderboardService leaderboard;
    private WealthHistoryService history;
    private EconomyService economy;
    private AutoUpdateService autoUpdateService;
    private WebDashboardServer webDashboard;
    private DiscordWebhookService discordService;

    @Override
    public void onInitialize() {
        instance = this;

        configManager = new ConfigManager(priceRegistry);
        configManager.initialize();
        commandConfig = CommandConfigLoader.load(configManager.configDir());

        ModAdvancements.register();

        PayloadTypeRegistry.playS2C().register(WealthChartsPayload.ID, WealthChartsPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ForbesPayload.ID, ForbesPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(WealthHudPayload.ID, WealthHudPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PriceTablePayload.ID, PriceTablePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ComparePayload.ID, ComparePayload.CODEC);

        ModCommands.register();

        ServerLifecycleEvents.SERVER_STARTED.register(this::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(this::onServerStopping);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (autoUpdateService != null) {
                autoUpdateService.tick(server);
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            if (autoUpdateService != null) {
                var result = autoUpdateService.recalculate(player);
                if (ServerPlayNetworking.canSend(player, WealthHudPayload.ID)) {
                    ServerPlayNetworking.send(player, new WealthHudPayload(result.total()));
                }
            }
            if (ServerPlayNetworking.canSend(player, PriceTablePayload.ID)) {
                ServerPlayNetworking.send(player, new PriceTablePayload(buildPriceTableJson()));
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var uuid = handler.getPlayer().getUuid();
            if (autoUpdateService != null) {
                autoUpdateService.forget(uuid);
            }
            if (wealthCache != null) {
                wealthCache.invalidate(uuid);
            }
            ModCommands.forgetPlayer(uuid);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayerEntity player && autoUpdateService != null) {
                autoUpdateService.recalculateAndRecordHistory(player);
            }
        });

        LOGGER.info("Minecraft Wealth initialized with {} priced items", priceRegistry.size());
    }

    private void onServerStarted(MinecraftServer server) {
        Path worldDataDir = server.getSavePath(WorldSavePath.ROOT).resolve(MOD_ID);

        // Recreate storage services per world so switching worlds in singleplayer never reuses terminated executors
        // or mixes balances/leaderboards/history across saves.
        economy = new EconomyService(worldDataDir);
        leaderboard = new LeaderboardService(worldDataDir);
        history = new WealthHistoryService(worldDataDir);
        wealthCalculator = new WealthCalculator(priceRegistry, economy);
        wealthCache = new WealthCache(wealthCalculator);
        autoUpdateService = new AutoUpdateService(wealthCalculator, leaderboard, history, wealthCache);

        DiscordWebhookConfig discordConfig = DiscordWebhookConfigLoader.load(configManager.configDir());
        commandConfig = CommandConfigLoader.load(configManager.configDir());
        discordService = new DiscordWebhookService(discordConfig);
        leaderboard.setTopChangeListener((newTop, previousTop) -> {
            if (previousTop != null && discordService != null) {
                discordService.announceNewRichest(newTop.playerName(), newTop.wealth());
            }
        });

        leaderboard.load();
        history.load();
        economy.load();

        WebDashboardConfig webConfig = WebDashboardConfigLoader.load(configManager.configDir());
        if (webConfig.enabled()) {
            webDashboard = new WebDashboardServer(leaderboard);
            try {
                webDashboard.start(webConfig.port());
            } catch (IOException e) {
                LOGGER.error("Failed to start web dashboard on port {}", webConfig.port(), e);
                webDashboard = null;
            }
        }
    }

    private void onServerStopping(MinecraftServer server) {
        if (leaderboard != null) {
            leaderboard.shutdown();
        }
        if (history != null) {
            history.shutdown();
        }
        if (economy != null) {
            economy.shutdown();
        }
        if (webDashboard != null) {
            webDashboard.stop();
            webDashboard = null;
        }
        discordService = null;
        autoUpdateService = null;
        wealthCache = null;
        wealthCalculator = null;
    }

    public void onPricesReloaded(MinecraftServer server) {
        commandConfig = CommandConfigLoader.load(configManager.configDir());
        if (wealthCache != null) {
            wealthCache.clear();
        }
        String json = buildPriceTableJson();
        for (ServerPlayerEntity online : server.getPlayerManager().getPlayerList()) {
            server.getPlayerManager().sendCommandTree(online);
            if (autoUpdateService != null) {
                autoUpdateService.recalculate(online);
            }
            if (ServerPlayNetworking.canSend(online, PriceTablePayload.ID)) {
                ServerPlayNetworking.send(online, new PriceTablePayload(json));
            }
        }
    }

    public CommandConfig commandConfig() {
        return commandConfig;
    }

    public void setCommandConfig(CommandConfig commandConfig) {
        this.commandConfig = commandConfig;
    }

    public void refreshPlayerWealth(ServerPlayerEntity player) {
        if (wealthCache != null) {
            wealthCache.invalidate(player.getUuid());
        }
        if (autoUpdateService != null) {
            autoUpdateService.recalculate(player);
        }
    }

    public static MinecraftWealthMod getInstance() {
        return instance;
    }

    public PriceRegistry priceRegistry() {
        return priceRegistry;
    }

    public ConfigManager configManager() {
        return configManager;
    }

    public WealthCalculator wealthCalculator() {
        return wealthCalculator;
    }

    public WealthCache wealthCache() {
        return wealthCache;
    }

    public LeaderboardService leaderboard() {
        return leaderboard;
    }

    public WealthHistoryService history() {
        return history;
    }

    public EconomyService economy() {
        return economy;
    }

    public AutoUpdateService autoUpdateService() {
        return autoUpdateService;
    }

    public DiscordWebhookService discordService() {
        return discordService;
    }

    public String buildPriceTableJson() {
        Map<String, Double> stringKeyed = priceRegistry.snapshot().entrySet().stream()
                .collect(Collectors.toMap(e -> e.getKey().toString(), Map.Entry::getValue));
        PriceTableData data = new PriceTableData(stringKeyed, priceRegistry.getDefaultPrice());
        return GSON.toJson(data);
    }
}
