package org.jconomy.integration.spigot.harness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;

class DockerBuildToolsSpigotJarBuilder implements SpigotJarBuilder {

    private static final String CONTAINER_BUILD_TOOLS_JAR = "/opt/buildtools/BuildTools.jar";
    private static final String CONTAINER_OUTPUT_DIRECTORY = "/out";

    private final ProcessRunner processRunner;
    private final String runtimeImageName;

    DockerBuildToolsSpigotJarBuilder(ProcessRunner processRunner, String runtimeImageName) {
        this.processRunner = Objects.requireNonNull(processRunner, "processRunner");
        this.runtimeImageName = Objects.requireNonNull(runtimeImageName, "runtimeImageName");
    }

    @Override
    public Path buildSpigotJar(Path buildToolsJar, String spigotVersion, Path workspace) {
        createDirectories(workspace);

        ProcessResult result = processRunner.run(
                List.of(
                        "docker", "run", "--rm",
                        "-v", buildToolsJar.toAbsolutePath() + ":" + CONTAINER_BUILD_TOOLS_JAR + ":ro",
                        "-v", workspace.toAbsolutePath() + ":" + CONTAINER_OUTPUT_DIRECTORY,
                        "-w", "/build",
                        runtimeImageName,
                        "java", "-jar", CONTAINER_BUILD_TOOLS_JAR,
                        "--rev", spigotVersion,
                        "--output-dir", CONTAINER_OUTPUT_DIRECTORY
                ),
                Duration.ofMinutes(30)
        );

        if (!result.isSuccess()) {
            throw new IllegalStateException("BuildTools failed to build Spigot jar.");
        }

        Path expectedSpigotJar = workspace.resolve("spigot-" + spigotVersion + ".jar");
        if (Files.exists(expectedSpigotJar)) {
            return expectedSpigotJar;
        }

        throw new IllegalStateException("BuildTools completed but no expected Spigot jar was found.");
    }

    private static void createDirectories(Path workspace) {
        try {
            Files.createDirectories(workspace);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to prepare BuildTools workspace.", exception);
        }
    }
}
