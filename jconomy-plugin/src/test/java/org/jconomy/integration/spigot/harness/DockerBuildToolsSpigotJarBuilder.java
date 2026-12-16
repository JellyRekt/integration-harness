package org.jconomy.integration.spigot.harness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

class DockerBuildToolsSpigotJarBuilder implements SpigotJarBuilder {

    private static final String CONTAINER_BUILD_TOOLS_JAR = "/opt/buildtools/BuildTools.jar";
    private static final String CONTAINER_OUTPUT_DIRECTORY = "/out";
    private static final int FAILURE_OUTPUT_LINES = 30;

    private final ProcessRunner processRunner;
    private final String runtimeImageName;
    private final Duration timeout;

    DockerBuildToolsSpigotJarBuilder(ProcessRunner processRunner, String runtimeImageName, Duration timeout) {
        this.processRunner = Objects.requireNonNull(processRunner, "processRunner");
        this.runtimeImageName = Objects.requireNonNull(runtimeImageName, "runtimeImageName");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
    }

    @Override
    public Path buildSpigotJar(Path buildToolsJar, String spigotVersion, Path workspace) {
        createDirectories(workspace);
        String containerName = "spigot-buildtools-" + UUID.randomUUID().toString().substring(0, 8);
        System.out.println("Building Spigot " + spigotVersion + " with BuildTools in container " + containerName
                + ". Follow it with: docker logs -f " + containerName);

        ProcessResult result = processRunner.run(
                List.of(
                        "docker", "run", "--rm",
                        "--name", containerName,
                        "-v", buildToolsJar.toAbsolutePath() + ":" + CONTAINER_BUILD_TOOLS_JAR + ":ro",
                        "-v", workspace.toAbsolutePath() + ":" + CONTAINER_OUTPUT_DIRECTORY,
                        "-w", "/build",
                        runtimeImageName,
                        "java", "-jar", CONTAINER_BUILD_TOOLS_JAR,
                        "--rev", spigotVersion,
                        "--output-dir", CONTAINER_OUTPUT_DIRECTORY
                ),
                timeout
        );

        if (result.timedOut()) {
            processRunner.run(List.of("docker", "kill", containerName), Duration.ofSeconds(30));
            throw new IllegalStateException("BuildTools timed out after " + timeout + ".");
        }

        if (!result.isSuccess()) {
            throw new IllegalStateException("BuildTools failed to build Spigot jar. Last output:\n" + lastLines(result));
        }

        Path expectedSpigotJar = workspace.resolve("spigot-" + spigotVersion + ".jar");
        if (Files.exists(expectedSpigotJar)) {
            return expectedSpigotJar;
        }

        throw new IllegalStateException("BuildTools completed but no expected Spigot jar was found.");
    }

    private static String lastLines(ProcessResult result) {
        List<String> lines = (result.stdout() + "\n" + result.stderr()).strip().lines().toList();
        return String.join("\n", lines.subList(Math.max(0, lines.size() - FAILURE_OUTPUT_LINES), lines.size()));
    }

    private static void createDirectories(Path workspace) {
        try {
            Files.createDirectories(workspace);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to prepare BuildTools workspace.", exception);
        }
    }
}
