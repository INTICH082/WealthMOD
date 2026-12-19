package com.mcwealth.mod.client;

import com.mcwealth.mod.MinecraftWealthModNeoForge;
import com.mcwealth.mod.client.hud.WealthHud;
import com.mcwealth.mod.client.hud.WealthHudState;
import com.mcwealth.mod.client.price.ClientPriceCache;
import com.mcwealth.mod.client.price.PriceTooltip;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public final class MinecraftWealthModNeoForgeClient {

    private static final KeyMapping TOGGLE_HUD_KEY = new KeyMapping(
            "key.minecraftwealth.toggle_hud",
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            "key.category.minecraftwealth");

    private MinecraftWealthModNeoForgeClient() {
    }

    @EventBusSubscriber(modid = MinecraftWealthModNeoForge.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_HUD_KEY);
        }
    }

    @EventBusSubscriber(modid = MinecraftWealthModNeoForge.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameEvents {
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            while (TOGGLE_HUD_KEY.consumeClick()) {
                WealthHudState.toggle();
            }
        }

        @SubscribeEvent
        public static void onRenderGui(RenderGuiEvent.Post event) {
            WealthHud.render(event.getGuiGraphics());
        }

        @SubscribeEvent
        public static void onItemTooltip(ItemTooltipEvent event) {
            PriceTooltip.onTooltip(event);
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientPriceCache.clear();
            WealthHudState.reset();
        }
    }
}
