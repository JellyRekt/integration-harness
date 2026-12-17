package org.jconomy.extension.testing;

import java.nio.file.Path;
import java.util.List;

record RunWorkspaceRequest(
        String testId,
        Path cachedSpigotJar,
        List<Path> pluginJars,
        List<Path> extensionJars,
        List<String> knownPlayers
) {
}
