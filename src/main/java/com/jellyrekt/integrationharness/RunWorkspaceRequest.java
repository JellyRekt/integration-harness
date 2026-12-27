package com.jellyrekt.integrationharness;

import java.nio.file.Path;
import java.util.List;

record RunWorkspaceRequest(
        String testId,
        Path cachedSpigotJar,
        List<Path> pluginJars,
        List<String> knownPlayers,
        List<SeedFile> seedFiles,
        List<CopiedFile> copiedFiles
) {
}
