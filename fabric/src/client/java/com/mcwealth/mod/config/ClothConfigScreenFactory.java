package com.mcwealth.mod.config;

import com.mcwealth.mod.MinecraftWealthMod;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.io.IOException;

final class ClothConfigScreenFactory {

    private ClothConfigScreenFactory() {
    }

    static Screen create(Screen parent) {
        MinecraftWealthMod mod = MinecraftWealthMod.getInstance();
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Text.translatable("config.minecraftwealth.title"));

        ConfigCategory general = builder.getOrCreateCategory(Text.translatable("config.minecraftwealth.category.general"));
        ConfigEntryBuilder entry = builder.entryBuilder();

        double currentDefault = mod.priceRegistry().getDefaultPrice();

        general.addEntry(entry.startDoubleField(Text.translatable("config.minecraftwealth.default_price"), currentDefault)
                .setDefaultValue(0.0D)
                .setMin(0.0D)
                .setTooltip(Text.translatable("config.minecraftwealth.default_price.tooltip"))
                .setSaveConsumer(value -> {
                    if (!Double.isFinite(value) || value < 0.0D) {
                        return;
                    }
                    mod.priceRegistry().load(mod.priceRegistry().snapshot(), value);
                    try {
                        mod.configManager().save();
                        MinecraftClient client = MinecraftClient.getInstance();
                        if (client.getServer() != null) {
                            mod.onPricesReloaded(client.getServer());
                        }
                    } catch (IOException e) {
                        MinecraftWealthMod.LOGGER.error("Failed to persist config from Mod Menu screen", e);
                    }
                })
                .build());

        return builder.build();
    }
}
