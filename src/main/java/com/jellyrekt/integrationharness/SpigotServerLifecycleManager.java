package com.jellyrekt.integrationharness;

import org.testcontainers.containers.BindMode;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

class SpigotServerLifecycleManager {

    private static final String SERVER_DIRECTORY = "/server";
    private static final String NETWORK_ALIAS_PREFIX = "spigot-";
    private static final Duration RCON_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(250);

    private final String imageName;
    private final String rconPassword;
    private final Duration startupTimeout;
    private final Duration shutdownTimeout;

    SpigotServerLifecycleManager(String imageName, String rconPassword, Duration startupTimeout, Duration shutdownTimeout) {
        this.imageName = Objects.requireNonNull(imageName, "imageName");
        this.rconPassword = Objects.requireNonNull(rconPassword, "rconPassword");
        this.startupTimeout = Objects.requireNonNull(startupTimeout, "startupTimeout");
        this.shutdownTimeout = Objects.requireNonNull(shutdownTimeout, "shutdownTimeout");
    }

    RunningSpigotServer start(RunWorkspace workspace, Optional<String> dockerNetwork) {
        GenericContainer<?> container = new GenericContainer<>(DockerImageName.parse(imageName))
                .withFileSystemBind(workspace.runDirectory().toAbsolutePath().toString(), SERVER_DIRECTORY, BindMode.READ_WRITE)
                .withWorkingDirectory(SERVER_DIRECTORY)
                .withCommand("java", "-jar", "server.jar", "nogui")
                .withExposedPorts(RunWorkspace.CONTAINER_RCON_PORT)
                .waitingFor(new RconReadyWaitStrategy(POLL_INTERVAL).withStartupTimeout(startupTimeout));
        Optional<String> networkAlias = dockerNetwork.map(network -> joinNetwork(container, network));
        container.start();

        CommandExecutor commands = new RconCommandExecutor(
                container.getHost(),
                container.getMappedPort(RunWorkspace.CONTAINER_RCON_PORT),
                rconPassword,
                RCON_TIMEOUT
        );
        return new RunningSpigotServer(container, commands, networkAlias);
    }

    void stop(RunningSpigotServer server) {
        server.commands().execute("stop");
        awaitExit(server.container());
        server.container().stop();
    }

    private static String joinNetwork(GenericContainer<?> container, String dockerNetwork) {
        String alias = NETWORK_ALIAS_PREFIX + UUID.randomUUID().toString().substring(0, 8);
        container.withNetwork(new ExistingDockerNetwork(dockerNetwork)).withNetworkAliases(alias);
        return alias;
    }

    private void awaitExit(GenericContainer<?> container) {
        long deadline = System.nanoTime() + shutdownTimeout.toNanos();
        while (container.isRunning() && System.nanoTime() < deadline) {
            try {
                Thread.sleep(POLL_INTERVAL.toMillis());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
