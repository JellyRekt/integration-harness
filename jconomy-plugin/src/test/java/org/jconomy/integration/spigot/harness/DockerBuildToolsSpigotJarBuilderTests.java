package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DockerBuildToolsSpigotJarBuilderTests {

    @TempDir
    Path tempDir;

    private final List<List<String>> commands = new ArrayList<>();

    @Test
    void buildRunsBuildToolsInsideTheContainerAndWritesOnlyTheJarToTheWorkspace() throws IOException {
        Path buildToolsJar = Files.writeString(tempDir.resolve("BuildTools.jar"), "buildtools");
        Path workspace = Path.of("").toAbsolutePath().relativize(tempDir.resolve("workspace"));

        assertThrows(IllegalStateException.class, () -> builder(1).buildSpigotJar(buildToolsJar, "1.21.8", workspace));

        List<String> command = commands.getFirst();
        assertTrue(command.contains(buildToolsJar.toAbsolutePath() + ":/opt/buildtools/BuildTools.jar:ro"));
        assertTrue(command.contains(workspace.toAbsolutePath() + ":/out"));
        assertEquals("/build", command.get(command.indexOf("-w") + 1));
        assertEquals(
                List.of("java", "-jar", "/opt/buildtools/BuildTools.jar", "--rev", "1.21.8", "--output-dir", "/out"),
                command.subList(command.size() - 7, command.size()));
        assertFalse(Files.exists(workspace.resolve("BuildTools.jar")));
    }

    @Test
    void buildKillsTheContainerAndReportsATimeout() throws IOException {
        Path buildToolsJar = Files.writeString(tempDir.resolve("BuildTools.jar"), "buildtools");
        ProcessRunner runner = (command, timeout) -> {
            commands.add(command);
            return new ProcessResult(-1, "", "", commands.size() == 1);
        };
        var builder = new DockerBuildToolsSpigotJarBuilder(runner, "runtime:image", Duration.ofMinutes(2));

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> builder.buildSpigotJar(buildToolsJar, "1.21.8", tempDir.resolve("workspace")));

        List<String> run = commands.getFirst();
        String containerName = run.get(run.indexOf("--name") + 1);
        assertEquals(List.of("docker", "kill", containerName), commands.get(1));
        assertEquals("BuildTools timed out after PT2M.", error.getMessage());
    }

    private DockerBuildToolsSpigotJarBuilder builder(int exitCode) {
        ProcessRunner runner = (command, timeout) -> {
            commands.add(command);
            return new ProcessResult(exitCode, "", "", false);
        };
        return new DockerBuildToolsSpigotJarBuilder(runner, "runtime:image", Duration.ofMinutes(30));
    }
}
