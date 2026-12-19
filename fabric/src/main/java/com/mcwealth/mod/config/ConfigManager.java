package com.mcwealth.mod.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mcwealth.mod.MinecraftWealthMod;
import com.mcwealth.mod.economy.PriceRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

public final class ConfigManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String BUNDLED_DEFAULT_PATH = "/data/minecraftwealth/default_prices.json";

    private final Path configDir;
    private final Path pricesFile;
    private final PriceRegistry registry;

    public ConfigManager(PriceRegistry registry) {
        this.registry = registry;
        this.configDir = FabricLoader.getInstance().getConfigDir().resolve("minecraftwealth");
        this.pricesFile = configDir.resolve("prices.json");
    }

    public Path configDir() {
        return configDir;
    }

    public void initialize() {
        try {
            Files.createDirectories(configDir);
            if (!Files.exists(pricesFile)) {
                seedDefaultFile();
            }
            reload();
        } catch (IOException | JsonParseException e) {
            MinecraftWealthMod.LOGGER.error("Failed to initialize Minecraft Wealth config, using bundled defaults in-memory", e);
            loadBundledDefaults();
        }
    }

    public int reload() throws IOException {
        try (Reader reader = Files.newBufferedReader(pricesFile, StandardCharsets.UTF_8)) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            if (root == null) {
                throw new IOException("prices.json is empty or null");
            }
            return applyJson(root);
        } catch (JsonParseException e) {
            throw new IOException("Invalid JSON in prices.json", e);
        }
    }

    private void seedDefaultFile() throws IOException {
        try (InputStream in = ConfigManager.class.getResourceAsStream(BUNDLED_DEFAULT_PATH)) {
            if (in == null) {
                throw new IOException("Bundled default price list missing from jar: " + BUNDLED_DEFAULT_PATH);
            }
            Path tmp = pricesFile.resolveSibling(pricesFile.getFileName() + ".tmp");
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            moveReplacing(tmp, pricesFile);
            MinecraftWealthMod.LOGGER.info("Seeded default price list at {}", pricesFile);
        }
    }

    private void loadBundledDefaults() {
        try (InputStream in = ConfigManager.class.getResourceAsStream(BUNDLED_DEFAULT_PATH)) {
            if (in == null) {
                MinecraftWealthMod.LOGGER.error("Bundled default price list missing from jar: {}", BUNDLED_DEFAULT_PATH);
                return;
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject root = GSON.fromJson(reader, JsonObject.class);
                if (root != null) {
                    applyJson(root);
                }
            }
        } catch (IOException | JsonParseException e) {
            MinecraftWealthMod.LOGGER.error("Could not even load bundled default prices; wealth values will all be 0", e);
        }
    }

    private int applyJson(JsonObject root) {
        Map<Identifier, Double> parsed = new HashMap<>();
        double defaultPrice = 0.0D;
        if (root.has("default_price") && root.get("default_price").isJsonPrimitive()) {
            double candidate = root.get("default_price").getAsDouble();
            if (Double.isFinite(candidate) && candidate >= 0.0D) {
                defaultPrice = candidate;
            } else {
                MinecraftWealthMod.LOGGER.warn("Ignoring invalid default_price in prices.json: {}", candidate);
            }
        }
        JsonObject prices = root.has("prices") && root.get("prices").isJsonObject()
                ? root.getAsJsonObject("prices")
                : null;
        if (prices != null) {
            for (Map.Entry<String, JsonElement> entry : prices.entrySet()) {
                Identifier id = Identifier.tryParse(entry.getKey());
                if (id == null) {
                    MinecraftWealthMod.LOGGER.warn("Skipping invalid item id in prices.json: {}", entry.getKey());
                    continue;
                }
                if (!entry.getValue().isJsonPrimitive()) {
                    MinecraftWealthMod.LOGGER.warn("Skipping non-numeric price for {} in prices.json", entry.getKey());
                    continue;
                }
                double value = entry.getValue().getAsDouble();
                if (!Double.isFinite(value) || value < 0.0D) {
                    MinecraftWealthMod.LOGGER.warn("Skipping invalid price {} for {} in prices.json", value, entry.getKey());
                    continue;
                }
                parsed.put(id, value);
            }
        }
        registry.load(parsed, defaultPrice);
        MinecraftWealthMod.LOGGER.info("Loaded {} item prices (default price {})", parsed.size(), defaultPrice);
        return parsed.size();
    }

    public void save() throws IOException {
        Files.createDirectories(configDir);
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        root.addProperty("default_price", registry.getDefaultPrice());
        JsonObject prices = new JsonObject();
        registry.snapshot().forEach((id, price) -> prices.addProperty(id.toString(), price));
        root.add("prices", prices);
        Path tmp = pricesFile.resolveSibling(pricesFile.getFileName() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
        }
        moveReplacing(tmp, pricesFile);
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
