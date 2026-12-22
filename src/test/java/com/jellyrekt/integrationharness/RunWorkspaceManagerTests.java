package com.jellyrekt.integrationharness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RunWorkspaceManagerTests {

    @TempDir
    Path tempDir;

    @Test
    void createWorkspaceRecreatesRunDirectoryAndCopiesArtifacts() throws IOException {
        Path runRoot = tempDir.resolve("target/integration-runs");
        Path staleDirectory = runRoot.resolve("jconomy-spigot-basic");
        Files.createDirectories(staleDirectory);
        Files.writeString(staleDirectory.resolve("stale.txt"), "old");

        Path cachedSpigotJar = tempDir.resolve("cache/spigot.jar");
        Path pluginJar = tempDir.resolve("build/JConomy.jar");
        Files.createDirectories(cachedSpigotJar.getParent());
        Files.createDirectories(pluginJar.getParent());
        Files.writeString(cachedSpigotJar, "spigot");
        Files.writeString(pluginJar, "plugin");
        Path vaultJar = Files.writeString(tempDir.resolve("build/VaultUnlocked-2.21.0.jar"), "vault");

        RunWorkspaceManager manager = new RunWorkspaceManager(runRoot);
        RunWorkspace workspace = manager.createWorkspace(new RunWorkspaceRequest(
                "jconomy-spigot-basic",
                cachedSpigotJar,
                List.of(pluginJar, vaultJar),
                List.of(),
                List.of("Alice", "Bob"),
                Optional.empty(),
                List.of()
        ));

        assertFalse(Files.exists(workspace.runDirectory().resolve("stale.txt")));
        assertEquals("spigot", Files.readString(workspace.runDirectory().resolve("server.jar")));
        assertEquals("plugin", Files.readString(workspace.runDirectory().resolve("plugins/JConomy.jar")));
        assertEquals("vault", Files.readString(workspace.runDirectory().resolve("plugins/VaultUnlocked-2.21.0.jar")));
    }

    @Test
    void createWorkspaceGeneratesCoreServerFilesAndKnownPlayerCache() throws IOException {
        Path cachedSpigotJar = tempDir.resolve("cache/spigot.jar");
        Path pluginJar = tempDir.resolve("build/JConomy.jar");
        Files.createDirectories(cachedSpigotJar.getParent());
        Files.createDirectories(pluginJar.getParent());
        Files.writeString(cachedSpigotJar, "spigot");
        Files.writeString(pluginJar, "plugin");

        RunWorkspaceManager manager = new RunWorkspaceManager(tempDir.resolve("target/integration-runs"));
        RunWorkspace workspace = manager.createWorkspace(new RunWorkspaceRequest(
                "jconomy-spigot-basic",
                cachedSpigotJar,
                List.of(pluginJar),
                List.of(),
                List.of("Alice", "Bob"),
                Optional.empty(),
                List.of()
        ));

        assertEquals("eula=true\n", Files.readString(workspace.runDirectory().resolve("eula.txt")));

        String serverProperties = Files.readString(workspace.runDirectory().resolve("server.properties"));
        assertTrue(serverProperties.contains("online-mode=false"));
        assertTrue(serverProperties.contains("rcon.port=25575"));

        String userCache = Files.readString(workspace.runDirectory().resolve("usercache.json"));
        assertTrue(userCache.contains("\"name\": \"Alice\""));
        assertTrue(userCache.contains("\"name\": \"Bob\""));
        assertFalse(userCache.contains("Mallory"));

        assertFalse(Files.exists(workspace.runDirectory().resolve("plugins/JConomy/config.yml")));
    }

    @Test
    void createWorkspaceGivesEachKnownPlayerSavedPlayerData() throws IOException {
        Path cachedSpigotJar = tempDir.resolve("cache/spigot.jar");
        Files.createDirectories(cachedSpigotJar.getParent());
        Files.writeString(cachedSpigotJar, "spigot");

        RunWorkspaceManager manager = new RunWorkspaceManager(tempDir.resolve("target/integration-runs"));
        RunWorkspace workspace = manager.createWorkspace(new RunWorkspaceRequest(
                "jconomy-spigot-basic",
                cachedSpigotJar,
                List.of(),
                List.of(),
                List.of("Alice", "Bob"),
                Optional.empty(),
                List.of()
        ));

        Path playerData = workspace.runDirectory().resolve("world/playerdata");
        PlayerDataEncoder encoder = new PlayerDataEncoder();
        assertArrayEquals(encoder.encode("Alice"), Files.readAllBytes(playerData.resolve("10920508-d5d8-3eed-93d2-92f193afe7d7.dat")));
        assertArrayEquals(encoder.encode("Bob"), Files.readAllBytes(playerData.resolve("faa5dca3-c3d4-354b-ae1b-dde9e5a14b3b.dat")));
        try (var files = Files.list(playerData)) {
            assertEquals(2, files.count());
        }
    }

    @Test
    void createWorkspaceInstallsExtensionJarsInJConomysExtensionsFolder() throws IOException {
        Path cachedSpigotJar = Files.createDirectories(tempDir.resolve("cache")).resolve("spigot.jar");
        Files.writeString(cachedSpigotJar, "spigot");
        Path extensionJar = Files.createDirectories(tempDir.resolve("build")).resolve("mysql-storage.jar");
        Files.writeString(extensionJar, "extension");

        RunWorkspaceManager manager = new RunWorkspaceManager(tempDir.resolve("target/integration-runs"));
        RunWorkspace workspace = manager.createWorkspace(new RunWorkspaceRequest(
                "jconomy-spigot-basic",
                cachedSpigotJar,
                List.of(),
                List.of(extensionJar),
                List.of(),
                Optional.empty(),
                List.of()
        ));

        assertEquals("extension",
                Files.readString(workspace.runDirectory().resolve("plugins/JConomy/extensions/mysql-storage.jar")));
    }

    @Test
    void createWorkspaceWithoutExtensionJarsCreatesNoExtensionsFolder() throws IOException {
        Path cachedSpigotJar = Files.createDirectories(tempDir.resolve("cache")).resolve("spigot.jar");
        Files.writeString(cachedSpigotJar, "spigot");

        RunWorkspaceManager manager = new RunWorkspaceManager(tempDir.resolve("target/integration-runs"));
        RunWorkspace workspace = manager.createWorkspace(new RunWorkspaceRequest(
                "jconomy-spigot-basic",
                cachedSpigotJar,
                List.of(),
                List.of(),
                List.of(),
                Optional.empty(),
                List.of()
        ));

        assertFalse(Files.exists(workspace.runDirectory().resolve("plugins/JConomy/extensions")));
    }

    @Test
    void createWorkspaceSeedsJConomysConfig() throws IOException {
        Path cachedSpigotJar = Files.createDirectories(tempDir.resolve("cache")).resolve("spigot.jar");
        Files.writeString(cachedSpigotJar, "spigot");
        String yaml = """
                storage:
                  mysql:
                    host: db
                """;

        RunWorkspaceManager manager = new RunWorkspaceManager(tempDir.resolve("target/integration-runs"));
        RunWorkspace workspace = manager.createWorkspace(new RunWorkspaceRequest(
                "jconomy-spigot-basic",
                cachedSpigotJar,
                List.of(),
                List.of(),
                List.of(),
                Optional.of(yaml),
                List.of()
        ));

        assertEquals(yaml, Files.readString(workspace.runDirectory().resolve("plugins/JConomy/config.yml")));
    }

    @Test
    void createWorkspaceSeedsFilesUnderPlugins() throws IOException {
        Path cachedSpigotJar = Files.createDirectories(tempDir.resolve("cache")).resolve("spigot.jar");
        Files.writeString(cachedSpigotJar, "spigot");

        RunWorkspaceManager manager = new RunWorkspaceManager(tempDir.resolve("target/integration-runs"));
        RunWorkspace workspace = manager.createWorkspace(new RunWorkspaceRequest(
                "seeded",
                cachedSpigotJar,
                List.of(),
                List.of(),
                List.of(),
                Optional.empty(),
                List.of(new SeedFile("GoldStandard/config.yml", "rate: 2\n"), new SeedFile("motd.txt", "hello"))
        ));

        assertEquals("rate: 2\n", Files.readString(workspace.runDirectory().resolve("plugins/GoldStandard/config.yml")));
        assertEquals("hello", Files.readString(workspace.runDirectory().resolve("plugins/motd.txt")));
    }
}
