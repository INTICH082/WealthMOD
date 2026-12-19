package com.mcwealth.mod.network;

import com.mcwealth.mod.MinecraftWealthModNeoForge;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PriceTablePayload(String json) implements CustomPacketPayload {

    public static final Type<PriceTablePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MinecraftWealthModNeoForge.MOD_ID, "price_table"));

    private static final int MAX_JSON_LENGTH = 2_000_000;

    public static final StreamCodec<RegistryFriendlyByteBuf, PriceTablePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_JSON_LENGTH), PriceTablePayload::json,
            PriceTablePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
