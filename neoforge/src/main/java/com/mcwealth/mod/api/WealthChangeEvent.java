package com.mcwealth.mod.api;

import com.mcwealth.mod.economy.WealthResult;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

public class WealthChangeEvent extends Event {

    private final ServerPlayer player;
    private final WealthResult result;

    public WealthChangeEvent(ServerPlayer player, WealthResult result) {
        this.player = player;
        this.result = result;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    public WealthResult getResult() {
        return result;
    }
}