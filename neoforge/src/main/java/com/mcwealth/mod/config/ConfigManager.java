package com.mcwealth.mod.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mcwealth.mod.economy.PriceRegistry;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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

    private static final Logger LOGGER = LoggerFactory.getLogger(ConfigManager.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String BUNDLED_DEFAULT_PATH = "/data/minecraftwealth/default_prices.json";

    private final Path configDir;
    private final Path pricesFile;
    private final Path pricesDropInDir;
    private final PriceRegistry registry;

    public ConfigManager(PriceRegistry registry) {
        this.registry = registry;
        this.configDir = FMLPaths.CONFIGDIR.get().resolve("minecraftwealth");
        this.pricesFile = configDir.resolve("prices.json");
        this.pricesDropInDir = configDir.resolve("prices.d");
    }

    public Path configDir() {
        return configDir;
    }

    public Path pricesDropInDir() {
        return pricesDropInDir;
    }

    public void initialize() {
        try {
            Files.createDirectories(configDir);
            Files.createDirectories(pricesDropInDir);
            if (!Files.exists(pricesFile)) {
                seedDefaultFile();
            }
            reload();
        } catch (IOException | JsonParseException e) {
            LOGGER.error("Failed to initialize Minecraft Wealth config, using bundled defaults in-memory", e);
            loadBundledDefaults();
        }
    }

    public int reload() throws IOException {
        Map<ResourceLocation, Double> merged = new HashMap<>();
        double defaultPrice;
        try (Reader reader = Files.newBufferedReader(pricesFile, StandardCharsets.UTF_8)) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            if (root == null) {
                throw new IOException("prices.json is empty or null");
            }
            defaultPrice = parseDefaultPrice(root);
            parsePricesInto(root, merged, "prices.json");
        } catch (JsonParseException e) {
            throw new IOException("Invalid JSON in prices.json", e);
        }

        // Load optional drop-in overrides from config/minecraftwealth/prices.d/*.json (e.g. create.json, ae2.json)
        if (Files.isDirectory(pricesDropInDir)) {
            try (var stream = Files.list(pricesDropInDir)) {
                var files = stream
                        .filter(p -> p.getFileName().toString().endsWith(".json") && Files.isRegularFile(p))
                        .sorted()
                        .toList();
                for (Path addonFile : files) {
                    try (Reader reader = Files.newBufferedReader(addonFile, StandardCharsets.UTF_8)) {
                        JsonObject root = GSON.fromJson(reader, JsonObject.class);
                        if (root != null) {
                            parsePricesInto(root, merged, "prices.d/" + addonFile.getFileName());
                        }
                    } catch (IOException | JsonParseException e) {
                        LOGGER.warn("Skipping invalid price addon file {}", addonFile.getFileName(), e);
                    }
                }
            }
        }

        registry.load(merged, defaultPrice);
        LOGGER.info("Loaded {} item prices (default price {})", merged.size(), defaultPrice);
        return merged.size();
    }

    private void seedDefaultFile() throws IOException {
        try (InputStream in = ConfigManager.class.getResourceAsStream(BUNDLED_DEFAULT_PATH)) {
            if (in == null) {
                throw new IOException("Bundled default price list missing from jar: " + BUNDLED_DEFAULT_PATH);
            }
            Path tmp = pricesFile.resolveSibling(pricesFile.getFileName() + ".tmp");
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            moveReplacing(tmp, pricesFile);
            LOGGER.info("Seeded default price list at {}", pricesFile);
        }
    }

    private void loadBundledDefaults() {
        try (InputStream in = ConfigManager.class.getResourceAsStream(BUNDLED_DEFAULT_PATH)) {
            if (in == null) {
                LOGGER.error("Bundled default price list missing from jar: {}", BUNDLED_DEFAULT_PATH);
                return;
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject root = GSON.fromJson(reader, JsonObject.class);
                if (root != null) {
                    applyJson(root);
                }
            }
        } catch (IOException | JsonParseException e) {
            LOGGER.error("Could not even load bundled default prices; wealth values will all be 0", e);
        }
    }

    private int applyJson(JsonObject root) {
        Map<ResourceLocation, Double> parsed = new HashMap<>();
        double defaultPrice = parseDefaultPrice(root);
        parsePricesInto(root, parsed, "default_prices.json");
        registry.load(parsed, defaultPrice);
        LOGGER.info("Loaded {} item prices (default price {})", parsed.size(), defaultPrice);
        return parsed.size();
    }

    private static double parseDefaultPrice(JsonObject root) {
        if (root.has("default_price") && root.get("default_price").isJsonPrimitive()) {
            double candidate = root.get("default_price").getAsDouble();
            if (Double.isFinite(candidate) && candidate >= 0.0D) {
                return candidate;
            }
            LOGGER.warn("Ignoring invalid default_price in prices.json: {}", candidate);
        }
        return 0.0D;
    }

    private static void parsePricesInto(JsonObject root, Map<ResourceLocation, Double> target, String sourceName) {
        // Accept both { "prices": { "mod:item": 10 } } and flat { "mod:item": 10 } drop-in files.
        JsonObject prices = root.has("prices") && root.get("prices").isJsonObject()
                ? root.getAsJsonObject("prices")
                : root;
        for (Map.Entry<String, JsonElement> entry : prices.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("_") || key.equals("version") || key.equals("note") || key.equals("default_price")) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id == null) {
                LOGGER.warn("Skipping invalid item id in {}: {}", sourceName, key);
                continue;
            }
            if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isNumber()) {
                LOGGER.warn("Skipping non-numeric price for {} in {}", key, sourceName);
                continue;
            }
            double value = entry.getValue().getAsDouble();
            if (!Double.isFinite(value) || value < 0.0D) {
                LOGGER.warn("Skipping invalid price {} for {} in {}", value, key, sourceName);
                continue;
            }
            target.put(id, value);
        }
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
