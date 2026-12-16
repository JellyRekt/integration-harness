package org.jconomy.integration.spigot.harness;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;

class ProcessDockerClient implements DockerClient {

    private final Path buildContext;
    private final ToIntFunction<List<String>> commandRunner;

    ProcessDockerClient(Path buildContext) {
        this(buildContext, ProcessDockerClient::runWithInheritedIo);
    }

    ProcessDockerClient(Path buildContext, ToIntFunction<List<String>> commandRunner) {
        this.buildContext = Objects.requireNonNull(buildContext, "buildContext");
        this.commandRunner = Objects.requireNonNull(commandRunner, "commandRunner");
    }

    @Override
    public boolean imageExists(String imageName) {
        return commandRunner.applyAsInt(List.of("docker", "image", "inspect", imageName)) == 0;
    }

    @Override
    public void buildImage(String imageName) {
        int exitCode = commandRunner.applyAsInt(
                List.of("docker", "build", "-t", imageName, buildContext.toAbsolutePath().toString())
        );
        if (exitCode != 0) {
            throw new IllegalStateException("Failed to build Docker image: " + imageName);
        }
    }

    private static int runWithInheritedIo(List<String> command) {
        ProcessBuilder builder = new ProcessBuilder(command).inheritIO();

        try {
            Process process = builder.start();
            return process.waitFor();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to execute Docker command.", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Docker command was interrupted.", exception);
        }
    }
}
