package com.jellyrekt.integrationharness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TestServerTests {

    @TempDir
    Path tempDir;

    @Test
    void startFailsBeforeUsingDockerWithoutAnyPlugin() {
        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> TestServer.builder("no-plugin").start()
        );

        assertEquals("Install at least one plugin with pluginJars(...) or plugins(...)", error.getMessage());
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
    void startFailsBeforeUsingDockerNamingTheMissingOneOfSeveralPluginJars() throws IOException {
        Path presentJar = Files.createFile(tempDir.resolve("GoldStandard.jar"));
        Path missingJar = tempDir.resolve("TestEconomyProvider.jar");

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> TestServer.builder("missing-second-jar").pluginJars(presentJar, missingJar).start()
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

        assertEquals("Path must stay under plugins/: ../server.properties", error.getMessage());
    }

    @Test
    void copyFileRejectsAPathOutsidePlugins() {
        TestServer.Builder builder = TestServer.builder("escaping-copy");

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> builder.copyFile(tempDir.resolve("extension.jar"), "../server.jar")
        );

        assertEquals("Path must stay under plugins/: ../server.jar", error.getMessage());
    }

    @Test
    void startFailsBeforeUsingDockerNamingTheMissingOneOfSeveralFilesToCopy() throws IOException {
        Path pluginJar = Files.createFile(tempDir.resolve("JConomy.jar"));
        Path presentFile = Files.createFile(tempDir.resolve("present-extension.jar"));
        Path missingFile = tempDir.resolve("missing-extension.jar");

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> TestServer.builder("missing-copy")
                        .pluginJar(pluginJar)
                        .copyFile(presentFile, "JConomy/extensions/present-extension.jar")
                        .copyFile(missingFile, "JConomy/extensions/missing-extension.jar")
                        .start()
        );

        assertEquals("File to copy is missing or not a regular file: " + missingFile, error.getMessage());
    }

    @Test
    void startFailsBeforeUsingDockerWhenAFileToCopyIsADirectory() throws IOException {
        Path pluginJar = Files.createFile(tempDir.resolve("JConomy.jar"));
        Path directory = Files.createDirectory(tempDir.resolve("extensions"));

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> TestServer.builder("directory-copy")
                        .pluginJar(pluginJar)
                        .copyFile(directory, "JConomy/extensions")
                        .start()
        );

        assertEquals("File to copy is missing or not a regular file: " + directory, error.getMessage());
    }
}
