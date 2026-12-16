package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DockerBuildToolsSpigotJarBuilderTests {

    @TempDir
    Path tempDir;

    @Test
    void buildMountsARelativeWorkspaceByItsAbsolutePath() throws IOException {
        Path buildToolsJar = Files.writeString(tempDir.resolve("BuildTools.jar"), "buildtools");
        Path workspace = Path.of("").toAbsolutePath().relativize(tempDir.resolve("workspace"));
        List<List<String>> commands = new ArrayList<>();
        ProcessRunner failingRunner = (command, timeout) -> {
            commands.add(command);
            return new ProcessResult(1, "", "failed", false);
        };

        var builder = new DockerBuildToolsSpigotJarBuilder(failingRunner, "runtime:image");
        assertThrows(IllegalStateException.class, () -> builder.buildSpigotJar(buildToolsJar, "1.21.8", workspace));

        assertTrue(commands.getFirst().contains(workspace.toAbsolutePath() + ":/build"));
    }
}
