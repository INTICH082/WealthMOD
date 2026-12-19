package com.mcwealth.mod.client.network;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mcwealth.mod.MinecraftWealthModNeoForge;
import com.mcwealth.mod.client.hud.WealthHudState;
import com.mcwealth.mod.client.price.ClientPriceCache;
import com.mcwealth.mod.network.ChartData;
import com.mcwealth.mod.network.CompareData;
import com.mcwealth.mod.network.ComparePayload;
import com.mcwealth.mod.network.ForbesData;
import com.mcwealth.mod.network.ForbesPayload;
import com.mcwealth.mod.network.PriceTableData;
import com.mcwealth.mod.network.PriceTablePayload;
import com.mcwealth.mod.network.WealthChartsPayload;
import com.mcwealth.mod.network.WealthHudPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ModNetworkingClient {

    private static final Gson GSON = new Gson();

    private ModNetworkingClient() {
    }

    public static void handleCharts(WealthChartsPayload payload, IPayloadContext context) {
        ChartData data = parse(payload.json(), ChartData.class);
        if (data != null) {
            context.enqueueWork(() -> ClientScreenOpener.openCharts(data));
        }
    }

    public static void handleForbes(ForbesPayload payload, IPayloadContext context) {
        ForbesData data = parse(payload.json(), ForbesData.class);
        if (data != null) {
            context.enqueueWork(() -> ClientScreenOpener.openForbes(data));
        }
    }

    public static void handleHud(WealthHudPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WealthHudState.update(payload.total()));
    }

    public static void handlePriceTable(PriceTablePayload payload, IPayloadContext context) {
        PriceTableData data = parse(payload.json(), PriceTableData.class);
        if (data != null && data.prices() != null) {
            context.enqueueWork(() -> ClientPriceCache.update(data.prices(), data.defaultPrice()));
        }
    }

    public static void handleCompare(ComparePayload payload, IPayloadContext context) {
        CompareData data = parse(payload.json(), CompareData.class);
        if (data != null) {
            context.enqueueWork(() -> ClientScreenOpener.openCompare(data));
        }
    }

    private static <T> T parse(String json, Class<T> type) {
        try {
            return GSON.fromJson(json, type);
        } catch (JsonParseException e) {
            MinecraftWealthModNeoForge.LOGGER.warn("Failed to parse {} payload from server", type.getSimpleName(), e);
            return null;
        }
    }
}
