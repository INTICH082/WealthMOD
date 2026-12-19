package com.mcwealth.mod.schedule;

import com.mcwealth.mod.advancement.WealthMilestoneCriterion;
import com.mcwealth.mod.api.WealthChangeEvent;
import com.mcwealth.mod.economy.InventoryFingerprint;
import com.mcwealth.mod.economy.WealthCache;
import com.mcwealth.mod.economy.WealthCalculator;
import com.mcwealth.mod.economy.WealthResult;
import com.mcwealth.mod.network.ModNetworking;
import com.mcwealth.mod.network.WealthHudPayload;
import com.mcwealth.mod.storage.LeaderboardService;
import com.mcwealth.mod.storage.WealthHistoryService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AutoUpdateService {

    private static final int FINGERPRINT_CHECKS_PER_TICK = 4;
    private static final int HISTORY_INTERVAL_TICKS = 6000;

    private final WealthCalculator calculator;
    private final LeaderboardService leaderboard;
    private final WealthHistoryService history;
    private final WealthCache cache;
    private final WealthMilestoneCriterion milestoneCriterion;

    private final Map<UUID, WealthResult> lastResults = new ConcurrentHashMap<>();
    private final Map<UUID, Long> fingerprints = new ConcurrentHashMap<>();
    private int checkCursor = 0;
    private long tickCounter = 0;

    public AutoUpdateService(WealthCalculator calculator, LeaderboardService leaderboard,
                              WealthHistoryService history, WealthCache cache,
                              WealthMilestoneCriterion milestoneCriterion) {
        this.calculator = calculator;
        this.leaderboard = leaderboard;
        this.history = history;
        this.cache = cache;
        this.milestoneCriterion = milestoneCriterion;
    }

    public void tick(MinecraftServer server) {
        tickCounter++;

        List<ServerPlayer> online = server.getPlayerList().getPlayers();
        if (online.isEmpty()) {
            checkCursor = 0;
        } else {
            if (checkCursor >= online.size()) {
                checkCursor = 0;
            }

            int checked = 0;
            int start = checkCursor;
            while (checked < FINGERPRINT_CHECKS_PER_TICK && checked < online.size()) {
                ServerPlayer player = online.get(checkCursor);
                checkCursor = (checkCursor + 1) % online.size();
                checked++;

                long currentFingerprint = InventoryFingerprint.compute(player);
                Long previous = fingerprints.get(player.getUUID());
                if (previous == null || previous != currentFingerprint) {
                    fingerprints.put(player.getUUID(), currentFingerprint);
                    recalculate(player);
                }

                if (checkCursor == start) {
                    break;
                }
            }
        }

        if (tickCounter % HISTORY_INTERVAL_TICKS == 0) {
            for (WealthResult result : lastResults.values()) {
                int rank = leaderboard.rankOf(result.playerId());
                history.record(result, rank);
            }
        }
    }

    public WealthResult recalculate(ServerPlayer player) {
        WealthResult result = calculator.calculate(player);
        cache.put(result);
        fingerprints.put(player.getUUID(), InventoryFingerprint.compute(player));
        leaderboard.update(result.playerId(), result.playerName(), result.total());
        lastResults.put(result.playerId(), result);
        milestoneCriterion.trigger(player, result.total());
        NeoForge.EVENT_BUS.post(new WealthChangeEvent(player, result));
        ModNetworking.sendIfSupported(player, new WealthHudPayload(result.total()));
        return result;
    }

    public WealthResult recalculateAndRecordHistory(ServerPlayer player) {
        WealthResult result = recalculate(player);
        int rank = leaderboard.rankOf(player.getUUID());
        history.record(result, rank);
        return result;
    }

    public void forget(UUID playerId) {
        fingerprints.remove(playerId);
        lastResults.remove(playerId);
    }

    public WealthResult getLastResult(UUID playerId) {
        return lastResults.get(playerId);
    }
}
