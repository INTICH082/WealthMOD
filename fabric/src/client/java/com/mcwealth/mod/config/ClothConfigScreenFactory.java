package com.mcwealth.mod.config;

import com.mcwealth.mod.MinecraftWealthMod;
import com.mcwealth.mod.command.CommandConfig;
import com.mcwealth.mod.command.CommandConfigLoader;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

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
                    } catch (IOException e) {
                        MinecraftWealthMod.LOGGER.error("Failed to persist config from Mod Menu screen", e);
                    }
                })
                .build());

        CommandConfig currentCmds = mod.commandConfig();
        AtomicBoolean wealth = new AtomicBoolean(currentCmds.wealth());
        AtomicBoolean wealthGraph = new AtomicBoolean(currentCmds.wealthGraph());
        AtomicBoolean wealthCompare = new AtomicBoolean(currentCmds.wealthCompare());
        AtomicBoolean wealthPay = new AtomicBoolean(currentCmds.wealthPay());
        AtomicBoolean wealthEconomy = new AtomicBoolean(currentCmds.wealthEconomy());
        AtomicBoolean wealthDiscord = new AtomicBoolean(currentCmds.wealthDiscord());
        AtomicBoolean wealthReload = new AtomicBoolean(currentCmds.wealthReload());
        AtomicBoolean forbes = new AtomicBoolean(currentCmds.forbes());

        ConfigCategory commands = builder.getOrCreateCategory(Text.translatable("config.minecraftwealth.category.commands"));
        commands.addEntry(entry.startBooleanToggle(Text.translatable("config.minecraftwealth.cmd.wealth"), wealth.get())
                .setDefaultValue(true).setSaveConsumer(wealth::set).build());
        commands.addEntry(entry.startBooleanToggle(Text.translatable("config.minecraftwealth.cmd.wealth_graph"), wealthGraph.get())
                .setDefaultValue(true).setSaveConsumer(wealthGraph::set).build());
        commands.addEntry(entry.startBooleanToggle(Text.translatable("config.minecraftwealth.cmd.wealth_compare"), wealthCompare.get())
                .setDefaultValue(true).setSaveConsumer(wealthCompare::set).build());
        commands.addEntry(entry.startBooleanToggle(Text.translatable("config.minecraftwealth.cmd.wealth_pay"), wealthPay.get())
                .setDefaultValue(true).setSaveConsumer(wealthPay::set).build());
        commands.addEntry(entry.startBooleanToggle(Text.translatable("config.minecraftwealth.cmd.wealth_economy"), wealthEconomy.get())
                .setDefaultValue(true).setSaveConsumer(wealthEconomy::set).build());
        commands.addEntry(entry.startBooleanToggle(Text.translatable("config.minecraftwealth.cmd.wealth_discord"), wealthDiscord.get())
                .setDefaultValue(true).setSaveConsumer(wealthDiscord::set).build());
        commands.addEntry(entry.startBooleanToggle(Text.translatable("config.minecraftwealth.cmd.wealth_reload"), wealthReload.get())
                .setDefaultValue(true).setSaveConsumer(wealthReload::set).build());
        commands.addEntry(entry.startBooleanToggle(Text.translatable("config.minecraftwealth.cmd.forbes"), forbes.get())
                .setDefaultValue(true).setSaveConsumer(forbes::set).build());

        builder.setSavingRunnable(() -> {
            CommandConfig updated = new CommandConfig(
                    wealth.get(), wealthGraph.get(), wealthCompare.get(), wealthPay.get(),
                    wealthEconomy.get(), wealthDiscord.get(), wealthReload.get(), forbes.get());
            mod.setCommandConfig(updated);
            try {
                CommandConfigLoader.save(mod.configManager().configDir(), updated);
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.getServer() != null) {
                    mod.onPricesReloaded(client.getServer());
                }
            } catch (IOException e) {
                MinecraftWealthMod.LOGGER.error("Failed to save commands.json from Mod Menu screen", e);
            }
        });

        return builder.build();
    }
}
