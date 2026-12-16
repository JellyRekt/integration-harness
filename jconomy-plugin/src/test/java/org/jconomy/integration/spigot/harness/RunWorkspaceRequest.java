package org.jconomy.integration.spigot.harness;

import java.nio.file.Path;
import java.util.List;

record RunWorkspaceRequest(
        String testId,
        Path cachedSpigotJar,
        List<Path> pluginJars,
        List<String> knownPlayers
) {
}
