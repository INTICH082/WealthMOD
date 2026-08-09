package com.mcwealth.mod.advancement;

import net.neoforged.bus.api.IEventBus;

public final class ModAdvancements {

    private ModAdvancements() {
    }

    public static void register(IEventBus modEventBus) {
        WealthMilestoneCriterion.TRIGGERS.register(modEventBus);
    }
}