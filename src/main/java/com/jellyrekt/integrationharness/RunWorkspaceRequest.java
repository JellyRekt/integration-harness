package com.jellyrekt.integrationharness;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

record RunWorkspaceRequest(
        String testId,
        Path cachedSpigotJar,
        List<Path> pluginJars,
        List<Path> extensionJars,
        List<String> knownPlayers,
        Optional<String> jconomyConfig,
        List<SeedFile> seedFiles
) {
}
