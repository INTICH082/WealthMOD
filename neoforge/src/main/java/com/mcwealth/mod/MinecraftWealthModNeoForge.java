package com.mcwealth.mod;

import com.google.gson.Gson;
import com.mcwealth.mod.advancement.ModAdvancements;
import com.mcwealth.mod.advancement.WealthMilestoneCriterion;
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
import com.mcwealth.mod.network.ModNetworking;
import com.mcwealth.mod.network.PriceTableData;
import com.mcwealth.mod.network.PriceTablePayload;
import com.mcwealth.mod.network.WealthHudPayload;
import com.mcwealth.mod.schedule.AutoUpdateService;
import com.mcwealth.mod.storage.EconomyService;
import com.mcwealth.mod.storage.LeaderboardService;
import com.mcwealth.mod.storage.WealthHistoryService;
import com.mcwealth.mod.web.WebDashboardConfig;
import com.mcwealth.mod.web.WebDashboardConfigLoader;
import com.mcwealth.mod.web.WebDashboardServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;

@Mod(MinecraftWealthModNeoForge.MOD_ID)
public final class MinecraftWealthModNeoForge {

    public static final String MOD_ID = "minecraftwealth";
    public static final Logger LOGGER = LoggerFactory.getLogger("Minecraft Wealth");

    private static final Gson GSON = new Gson();
    private static MinecraftWealthModNeoForge instance;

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

    public MinecraftWealthModNeoForge(IEventBus modEventBus) {
        instance = this;

        configManager = new ConfigManager(priceRegistry);
        configManager.initialize();
        commandConfig = CommandConfigLoader.load(configManager.configDir());

        ModAdvancements.register(modEventBus);
        modEventBus.addListener(ModNetworking::registerPayloads);
        NeoForge.EVENT_BUS.register(this);

        LOGGER.info("Minecraft Wealth (NeoForge) initialized with {} priced items", priceRegistry.size());
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        Path worldDataDir = event.getServer().getWorldPath(LevelResource.ROOT).resolve(MOD_ID);

        // Recreate storage services per world so switching worlds in singleplayer never reuses terminated executors
        // or mixes balances/leaderboards/history across saves.
        economy = new EconomyService(worldDataDir);
        leaderboard = new LeaderboardService(worldDataDir);
        history = new WealthHistoryService(worldDataDir);
        wealthCalculator = new WealthCalculator(priceRegistry, economy);
        wealthCache = new WealthCache(wealthCalculator);
        autoUpdateService = new AutoUpdateService(wealthCalculator, leaderboard, history, wealthCache,
                WealthMilestoneCriterion.WEALTH_MILESTONE.get());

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

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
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

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (autoUpdateService != null) {
            autoUpdateService.tick(event.getServer());
        }
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        ModCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (autoUpdateService != null) {
                var result = autoUpdateService.recalculate(player);
                ModNetworking.sendIfSupported(player, new WealthHudPayload(result.total()));
            }
            ModNetworking.sendIfSupported(player, new PriceTablePayload(buildPriceTableJson()));
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (autoUpdateService != null) {
                autoUpdateService.forget(player.getUUID());
            }
            if (wealthCache != null) {
                wealthCache.invalidate(player.getUUID());
            }
            ModCommands.forgetPlayer(player.getUUID());
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && autoUpdateService != null) {
            autoUpdateService.recalculateAndRecordHistory(player);
        }
    }

    public void onPricesReloaded(MinecraftServer server) {
        commandConfig = CommandConfigLoader.load(configManager.configDir());
        if (wealthCache != null) {
            wealthCache.clear();
        }
        String json = buildPriceTableJson();
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            server.getPlayerList().sendPlayerPermissionLevel(online);
            if (autoUpdateService != null) {
                autoUpdateService.recalculate(online);
            }
            ModNetworking.sendIfSupported(online, new PriceTablePayload(json));
        }
    }

    public String buildPriceTableJson() {
        Map<String, Double> stringKeyed = priceRegistry.snapshot().entrySet().stream()
                .collect(Collectors.toMap(e -> e.getKey().toString(), Map.Entry::getValue));
        PriceTableData data = new PriceTableData(stringKeyed, priceRegistry.getDefaultPrice());
        return GSON.toJson(data);
    }

    public CommandConfig commandConfig() {
        return commandConfig;
    }

    public void refreshPlayerWealth(ServerPlayer player) {
        if (wealthCache != null) {
            wealthCache.invalidate(player.getUUID());
        }
        if (autoUpdateService != null) {
            autoUpdateService.recalculate(player);
        }
    }

    public static MinecraftWealthModNeoForge getInstance() {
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

    public WealthMilestoneCriterion milestoneCriterion() {
        return WealthMilestoneCriterion.WEALTH_MILESTONE.get();
    }
}
