package com.mcwealth.mod.network;

import com.mcwealth.mod.MinecraftWealthModNeoForge;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record WealthChartsPayload(String json) implements CustomPacketPayload {

    public static final Type<WealthChartsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MinecraftWealthModNeoForge.MOD_ID, "wealth_charts"));

    private static final int MAX_JSON_LENGTH = 500_000;

    public static final StreamCodec<RegistryFriendlyByteBuf, WealthChartsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_JSON_LENGTH), WealthChartsPayload::json,
            WealthChartsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
