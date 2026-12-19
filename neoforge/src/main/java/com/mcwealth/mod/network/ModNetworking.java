package com.mcwealth.mod.network;

import com.mcwealth.mod.client.network.ModNetworkingClient;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {

    private ModNetworking() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToClient(WealthChartsPayload.TYPE, WealthChartsPayload.STREAM_CODEC, ModNetworkingClient::handleCharts);
        registrar.playToClient(ForbesPayload.TYPE, ForbesPayload.STREAM_CODEC, ModNetworkingClient::handleForbes);
        registrar.playToClient(WealthHudPayload.TYPE, WealthHudPayload.STREAM_CODEC, ModNetworkingClient::handleHud);
        registrar.playToClient(PriceTablePayload.TYPE, PriceTablePayload.STREAM_CODEC, ModNetworkingClient::handlePriceTable);
        registrar.playToClient(ComparePayload.TYPE, ComparePayload.STREAM_CODEC, ModNetworkingClient::handleCompare);
    }

    public static boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return player.connection.hasChannel(type);
    }

    public static void sendIfSupported(ServerPlayer player, CustomPacketPayload payload) {
        if (canSend(player, payload.type())) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }
}
