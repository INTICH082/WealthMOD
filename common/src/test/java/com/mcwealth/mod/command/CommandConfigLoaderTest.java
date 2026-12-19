package com.mcwealth.mod.command;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandConfigLoaderTest {

    @Test
    void seedsDefaultsWhenMissing(@TempDir Path tempDir) {
        CommandConfig config = CommandConfigLoader.load(tempDir);
        assertTrue(config.wealth());
        assertTrue(config.wealthGraph());
        assertTrue(config.wealthCompare());
        assertTrue(config.wealthPay());
        assertTrue(config.wealthEconomy());
        assertTrue(config.wealthDiscord());
        assertTrue(config.wealthReload());
        assertTrue(config.forbes());
        assertTrue(Files.exists(tempDir.resolve("commands.json")));
    }

    @Test
    void savesAndReloadsIndividualToggles(@TempDir Path tempDir) throws IOException {
        CommandConfig custom = new CommandConfig(true, false, true, false, true, false, true, false);
        CommandConfigLoader.save(tempDir, custom);

        CommandConfig loaded = CommandConfigLoader.load(tempDir);
        assertTrue(loaded.wealth());
        assertFalse(loaded.wealthGraph());
        assertTrue(loaded.wealthCompare());
        assertFalse(loaded.wealthPay());
        assertTrue(loaded.wealthEconomy());
        assertFalse(loaded.wealthDiscord());
        assertTrue(loaded.wealthReload());
        assertFalse(loaded.forbes());
    }

    @Test
    void handlesCorruptedJsonAndMissingFields(@TempDir Path tempDir) throws IOException {
        Files.writeString(tempDir.resolve("commands.json"), "{bad");
        CommandConfig fallback = CommandConfigLoader.load(tempDir);
        assertTrue(fallback.wealth());
        assertTrue(fallback.forbes());

        Files.writeString(tempDir.resolve("commands.json"), "{\"wealthPay\": false}");
        CommandConfig partial = CommandConfigLoader.load(tempDir);
        assertFalse(partial.wealthPay());
        assertTrue(partial.wealth());
        assertTrue(partial.forbes());
    }
}
