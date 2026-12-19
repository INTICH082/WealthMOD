package com.mcwealth.mod.command;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class CommandConfigLoader {

    private static final Logger LOGGER = LoggerFactory.getLogger(CommandConfigLoader.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "commands.json";

    private CommandConfigLoader() {
    }

    public static CommandConfig load(Path configDir) {
        Path file = configDir.resolve(FILE_NAME);
        try {
            if (!Files.exists(file)) {
                CommandConfig defaults = CommandConfig.defaults();
                save(configDir, defaults);
                return defaults;
            }
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonObject root = GSON.fromJson(reader, JsonObject.class);
                if (root == null) {
                    return CommandConfig.defaults();
                }
                return new CommandConfig(
                        readBool(root, "wealth", true),
                        readBool(root, "wealthGraph", true),
                        readBool(root, "wealthCompare", true),
                        readBool(root, "wealthPay", true),
                        readBool(root, "wealthEconomy", true),
                        readBool(root, "wealthDiscord", true),
                        readBool(root, "wealthReload", true),
                        readBool(root, "forbes", true)
                );
            }
        } catch (IOException | JsonParseException e) {
            LOGGER.error("Failed to load commands.json, using default command settings", e);
            return CommandConfig.defaults();
        }
    }

    public static void save(Path configDir, CommandConfig config) throws IOException {
        Files.createDirectories(configDir);
        JsonObject root = new JsonObject();
        root.addProperty("_comment", "Enable or disable individual Minecraft Wealth chat commands. Run /wealth reload after editing.");
        root.addProperty("wealth", config.wealth());
        root.addProperty("wealthGraph", config.wealthGraph());
        root.addProperty("wealthCompare", config.wealthCompare());
        root.addProperty("wealthPay", config.wealthPay());
        root.addProperty("wealthEconomy", config.wealthEconomy());
        root.addProperty("wealthDiscord", config.wealthDiscord());
        root.addProperty("wealthReload", config.wealthReload());
        root.addProperty("forbes", config.forbes());

        Path file = configDir.resolve(FILE_NAME);
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static boolean readBool(JsonObject root, String key, boolean fallback) {
        if (!root.has(key) || !root.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return root.get(key).getAsBoolean();
    }
}
