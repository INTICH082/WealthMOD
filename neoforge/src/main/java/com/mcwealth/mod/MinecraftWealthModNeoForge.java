package com.mcwealth.mod;

import com.mcwealth.mod.advancement.ModAdvancements;
import com.mcwealth.mod.advancement.WealthMilestoneCriterion;
import com.mcwealth.mod.command.ModCommands;
import com.mcwealth.mod.config.ConfigManager;
import com.mcwealth.mod.discord.DiscordWebhookConfig;
import com.mcwealth.mod.discord.DiscordWebhookConfigLoader;
import com.mcwealth.mod.discord.DiscordWebhookService;
import com.mcwealth.mod.economy.PriceRegistry;
import com.mcwealth.mod.economy.WealthCache;
import com.mcwealth.mod.economy.WealthCalculator;
import com.mcwealth.mod.schedule.AutoUpdateService;
import com.mcwealth.mod.storage.EconomyService;
import com.mcwealth.mod.storage.LeaderboardService;
import com.mcwealth.mod.storage.WealthHistoryService;
import com.mcwealth.mod.web.WebDashboardConfig;
import com.mcwealth.mod.web.WebDashboardConfigLoader;
import com.mcwealth.mod.web.WebDashboardServer;
import net.minecraft.server.level.ServerPlayer;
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

// UNCERTAIN AREA (moderate risk): the exact NeoForge event class names/packages below
// (ServerTickEvent.Post, LivingDeathEvent, PlayerEvent.PlayerLoggedInEvent/-OutEvent,
// RegisterCommandsEvent) are my best understanding of the current NeoForge API for
// 1.21.1, but I couldn't compile against a real NeoForge environment to confirm the
// exact package paths or whether tick events use a Pre/Post split or the older
// TickEvent.ServerTickEvent.Phase style. If these don't resolve, search NeoForge's
// own examples mod / javadocs for the current names -- the event *handler bodies*
// (what each method does) should stay correct either way.
@Mod(MinecraftWealthModNeoForge.MOD_ID)
public final class MinecraftWealthModNeoForge {

    public static final String MOD_ID = "minecraftwealth";
    public static final Logger LOGGER = LoggerFactory.getLogger("Minecraft Wealth");

    private static MinecraftWealthModNeoForge instance;

    private final PriceRegistry priceRegistry = new PriceRegistry();
    private ConfigManager configManager;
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

        economy = new EconomyService(configManager.configDir());
        wealthCalculator = new WealthCalculator(priceRegistry, economy);
        wealthCache = new WealthCache(wealthCalculator);
        leaderboard = new LeaderboardService(configManager.configDir());
        history = new WealthHistoryService(configManager.configDir());

        ModAdvancements.register(modEventBus);
        autoUpdateService = new AutoUpdateService(wealthCalculator, leaderboard, history, wealthCache,
                WealthMilestoneCriterion.WEALTH_MILESTONE.get());

        modEventBus.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.register(this);

        LOGGER.info("Minecraft Wealth (NeoForge) initialized with {} priced items", priceRegistry.size());
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        DiscordWebhookConfig discordConfig = DiscordWebhookConfigLoader.load(configManager.configDir());
        discordService = new DiscordWebhookService(discordConfig);
        leaderboard.setTopChangeListener((newTop, previousTop) -> {
            if (previousTop != null) {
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
        leaderboard.shutdown();
        history.shutdown();
        economy.shutdown();
        if (webDashboard != null) {
            webDashboard.stop();
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        autoUpdateService.tick(event.getServer());
    }

    public void onRegisterCommands(RegisterCommandsEvent event) {
        ModCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            autoUpdateService.recalculate(player);
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            autoUpdateService.forget(player.getUUID());
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            autoUpdateService.recalculateAndRecordHistory(player);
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