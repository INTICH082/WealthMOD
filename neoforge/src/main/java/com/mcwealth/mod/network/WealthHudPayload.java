package com.mcwealth.mod.network;

import com.mcwealth.mod.MinecraftWealthModNeoForge;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record WealthHudPayload(double total) implements CustomPacketPayload {

    public static final Type<WealthHudPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MinecraftWealthModNeoForge.MOD_ID, "wealth_hud"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WealthHudPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, WealthHudPayload::total,
            WealthHudPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
