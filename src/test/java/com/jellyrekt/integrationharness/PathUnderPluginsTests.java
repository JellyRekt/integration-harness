package com.jellyrekt.integrationharness;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PathUnderPluginsTests {

    @Test
    void keepsAPathInsidePlugins() {
        PathUnderPlugins path = new PathUnderPlugins("GoldStandard/config.yml");

        assertEquals(Path.of("GoldStandard/config.yml"), path.value());
    }

    @Test
    void rejectsAPathThatLeavesPlugins() {
        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> new PathUnderPlugins("GoldStandard/../../server.properties")
        );

        assertEquals("Path must stay under plugins/: GoldStandard/../../server.properties", error.getMessage());
    }

    @Test
    void rejectsAnAbsolutePath() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> new PathUnderPlugins("/etc/passwd"));

        assertEquals("Path must stay under plugins/: /etc/passwd", error.getMessage());
    }

    @Test
    void rejectsABlankPath() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> new PathUnderPlugins(" "));

        assertEquals("Path must stay under plugins/:  ", error.getMessage());
    }
}
