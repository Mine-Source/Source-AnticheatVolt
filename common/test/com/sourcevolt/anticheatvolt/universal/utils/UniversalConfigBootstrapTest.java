package com.sourcevolt.anticheatvolt.universal.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sourcevolt.anticheatvolt.api.yaml.Configuration;

class UniversalConfigBootstrapTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void copiesPaperConfigFromTheBrandedBundledAssetsPathWithoutGlobalAdapter() {
        Path file = temporaryDirectory.resolve("paper/config.yml");
        Configuration config = UniversalUtils.loadConfig(file.toFile(), "config.yml");
        assertNotNull(config);
        assertTrue(file.toFile().isFile());
        assertFalse(config.getBoolean("punishments.staged.enabled", true));
        assertFalse(config.getBoolean("movement.prediction.shadow.enabled", true));
        assertTrue(config.getBoolean("log_alerts"));
    }

    @Test
    void copiesVelocityConfigFromTheSameBundledAssetsPath() {
        Path file = temporaryDirectory.resolve("velocity/config.yml");
        Configuration config = UniversalUtils.loadConfig(file.toFile(), "config_velocity.yml");
        assertNotNull(config);
        assertTrue(file.toFile().isFile());
        assertNotNull(config.get("plugin-messaging"));
    }
}
