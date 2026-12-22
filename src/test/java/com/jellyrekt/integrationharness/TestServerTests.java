package com.jellyrekt.integrationharness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TestServerTests {

    @TempDir
    Path tempDir;

    @Test
    void startFailsBeforeUsingDockerWithoutAPluginJar() {
        NullPointerException error = assertThrows(
                NullPointerException.class,
                () -> TestServer.builder("no-plugin").start()
        );

        assertEquals("pluginJar", error.getMessage());
    }

    @Test
    void startFailsBeforeUsingDockerWhenThePluginJarIsMissing() {
        Path missingJar = tempDir.resolve("GoldStandard.jar");

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> TestServer.builder("missing-jar").pluginJar(missingJar).start()
        );

        assertEquals("Plugin jar not found: " + missingJar, error.getMessage());
    }

    @Test
    void seedFileRejectsAPathOutsidePlugins() {
        TestServer.Builder builder = TestServer.builder("escaping-seed");

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> builder.seedFile("../server.properties", "online-mode=true")
        );

        assertEquals("Seed file path must stay under plugins/: ../server.properties", error.getMessage());
    }
}
