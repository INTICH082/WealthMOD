package com.mcwealth.mod.network;

import com.mcwealth.mod.MinecraftWealthMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record ComparePayload(String json) implements CustomPayload {

    public static final CustomPayload.Id<ComparePayload> ID =
            new CustomPayload.Id<>(Identifier.of(MinecraftWealthMod.MOD_ID, "compare"));

    private static final int MAX_JSON_LENGTH = 100_000;

    public static final PacketCodec<RegistryByteBuf, ComparePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.string(MAX_JSON_LENGTH), ComparePayload::json,
            ComparePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}