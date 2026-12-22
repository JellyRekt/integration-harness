package com.jellyrekt.integrationharness;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SeedFileTests {

    @Test
    void keepsAPathInsidePlugins() {
        SeedFile seedFile = new SeedFile("GoldStandard/config.yml", "rate: 2\n");

        assertEquals(Path.of("GoldStandard/config.yml"), seedFile.pathUnderPlugins());
    }

    @Test
    void rejectsAPathThatLeavesPlugins() {
        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> new SeedFile("GoldStandard/../../server.properties", "")
        );

        assertEquals("Seed file path must stay under plugins/: GoldStandard/../../server.properties", error.getMessage());
    }

    @Test
    void rejectsAnAbsolutePath() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> new SeedFile("/etc/passwd", ""));

        assertEquals("Seed file path must stay under plugins/: /etc/passwd", error.getMessage());
    }

    @Test
    void rejectsABlankPath() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> new SeedFile(" ", ""));

        assertEquals("Seed file path must stay under plugins/:  ", error.getMessage());
    }
}
