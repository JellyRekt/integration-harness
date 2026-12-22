package com.jellyrekt.integrationharness;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

class RunWorkspaceManager {

    private static final String USER_CACHE_EXPIRY = "2036-01-01 00:00:00 +0000";

    private final Path runRoot;
    private final PlayerDataEncoder playerDataEncoder = new PlayerDataEncoder();

    RunWorkspaceManager(Path runRoot) {
        this.runRoot = Objects.requireNonNull(runRoot, "runRoot");
    }

    RunWorkspace createWorkspace(RunWorkspaceRequest request) {
        Objects.requireNonNull(request, "request");

        Path runDirectory = runRoot.resolve(request.testId());
        recreateDirectory(runDirectory);

        createDirectories(runDirectory.resolve("plugins"));
        createDirectories(runDirectory.resolve("logs"));

        copy(request.cachedSpigotJar(), runDirectory.resolve("server.jar"));
        for (Path pluginJar : request.pluginJars()) {
            copy(pluginJar, runDirectory.resolve("plugins").resolve(pluginJar.getFileName()));
        }
        if (!request.extensionJars().isEmpty()) {
            Path extensionsDirectory = runDirectory.resolve(RunWorkspace.JCONOMY_DATA_FOLDER).resolve("extensions");
            createDirectories(extensionsDirectory);
            for (Path extensionJar : request.extensionJars()) {
                copy(extensionJar, extensionsDirectory.resolve(extensionJar.getFileName()));
            }
        }

        write(runDirectory.resolve("eula.txt"), "eula=true\n");
        write(runDirectory.resolve("server.properties"), serverProperties());
        write(runDirectory.resolve("usercache.json"), userCacheJson(request.knownPlayers()));
        for (String player : request.knownPlayers()) {
            write(runDirectory.resolve("world/playerdata").resolve(offlineUuid(player) + ".dat"), playerDataEncoder.encode(player));
        }
        request.jconomyConfig().ifPresent(yaml ->
                write(runDirectory.resolve(RunWorkspace.JCONOMY_DATA_FOLDER).resolve("config.yml"), yaml));
        for (SeedFile seedFile : request.seedFiles()) {
            write(runDirectory.resolve("plugins").resolve(seedFile.pathUnderPlugins()), seedFile.content());
        }

        return new RunWorkspace(runDirectory);
    }

    private void recreateDirectory(Path directory) {
        deleteRecursively(directory);
        createDirectories(directory);
    }

    private void createDirectories(Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to create directory: " + directory, exception);
        }
    }

    private void copy(Path source, Path destination) {
        try {
            Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to copy file from " + source + " to " + destination, exception);
        }
    }

    private void write(Path file, String content) {
        write(file, content.getBytes(StandardCharsets.UTF_8));
    }

    private void write(Path file, byte[] content) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, content);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to write file: " + file, exception);
        }
    }

    private String serverProperties() {
        return String.join("\n", List.of(
                "online-mode=false",
                "",
                "enable-rcon=true",
                "rcon.password=" + RunWorkspace.RCON_PASSWORD,
                "rcon.port=" + RunWorkspace.CONTAINER_RCON_PORT,
                "",
                "level-type=flat",
                "generate-structures=false",
                "spawn-npcs=false",
                "spawn-animals=false",
                "spawn-monsters=false",
                "view-distance=2",
                "simulation-distance=2",
                ""
        ));
    }

    private String userCacheJson(List<String> players) {
        StringBuilder json = new StringBuilder();
        json.append("[\n");

        for (int index = 0; index < players.size(); index++) {
            String player = players.get(index);
            UUID uuid = offlineUuid(player);

            json.append("  {\n");
            json.append("    \"name\": \"").append(player).append("\",\n");
            json.append("    \"uuid\": \"").append(uuid).append("\",\n");
            json.append("    \"expiresOn\": \"").append(USER_CACHE_EXPIRY).append("\"\n");
            json.append("  }");

            if (index < players.size() - 1) {
                json.append(",");
            }
            json.append("\n");
        }

        json.append("]\n");
        return json.toString();
    }

    private UUID offlineUuid(String player) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + player).getBytes(StandardCharsets.UTF_8));
    }

    private void deleteRecursively(Path root) {
        if (!Files.exists(root)) {
            return;
        }

        try (var paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException exception) {
                    throw new IllegalStateException("Failed to delete path: " + path, exception);
                }
            });
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to remove directory: " + root, exception);
        }
    }
}
