package com.mcwealth.mod.network;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mcwealth.mod.MinecraftWealthMod;
import com.mcwealth.mod.gui.CompareScreen;
import com.mcwealth.mod.gui.ForbesScreen;
import com.mcwealth.mod.gui.WealthChartsScreen;
import com.mcwealth.mod.hud.WealthHudState;
import com.mcwealth.mod.price.ClientPriceCache;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ModNetworkingClient {

    private static final Gson GSON = new Gson();

    private ModNetworkingClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(WealthChartsPayload.ID, (payload, context) -> {
            ChartData data = parse(payload.json(), ChartData.class);
            if (data != null) {
                context.client().execute(() -> context.client().setScreen(new WealthChartsScreen(data)));
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(ForbesPayload.ID, (payload, context) -> {
            ForbesData data = parse(payload.json(), ForbesData.class);
            if (data != null) {
                context.client().execute(() -> context.client().setScreen(new ForbesScreen(data)));
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(WealthHudPayload.ID, (payload, context) ->
                context.client().execute(() -> WealthHudState.update(payload.total())));

        ClientPlayNetworking.registerGlobalReceiver(PriceTablePayload.ID, (payload, context) -> {
            PriceTableData data = parse(payload.json(), PriceTableData.class);
            if (data != null && data.prices() != null) {
                context.client().execute(() -> ClientPriceCache.update(data.prices(), data.defaultPrice()));
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(ComparePayload.ID, (payload, context) -> {
            CompareData data = parse(payload.json(), CompareData.class);
            if (data != null) {
                context.client().execute(() -> context.client().setScreen(new CompareScreen(data)));
            }
        });
    }

    private static <T> T parse(String json, Class<T> type) {
        try {
            return GSON.fromJson(json, type);
        } catch (JsonParseException e) {
            MinecraftWealthMod.LOGGER.warn("Failed to parse {} payload from server", type.getSimpleName(), e);
            return null;
        }
    }
}
