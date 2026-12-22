package com.jellyrekt.integrationharness;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A Spigot server running JConomy in Docker, for integration tests of JConomy and its extensions.
 *
 * <p>Each server gets a fresh workspace under the run root ({@code -Dharness.integration.runRoot},
 * default {@code target/integration-runs}). The Spigot jar and pinned plugins are cached under the cache root
 * ({@code -Djellyrekt.test.cache}, {@code JELLYREKT_TEST_CACHE}, default {@code ~/.jellyrekt/test-cache}).
 * Docker must be running.
 *
 * <pre>{@code
 * JConomyTestServer server = JConomyTestServer.builder("my-test")
 *         .jconomyJar(jconomyJar)
 *         .knownPlayers("Alice")
 *         .start();
 * try {
 *     server.execute("jconomy account create Alice");
 * } finally {
 *     server.stop();
 * }
 * // assert on files under server.pluginDataFolder()
 * server.deleteWorkspace();
 * }</pre>
 */
public final class JConomyTestServer {

    private static final String LOCK_RESOURCE = "integration/spigot/artifacts-lock.json";
    private static final String VAULT_PLUGIN = "VaultUnlocked";
    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(2);
    private static final Duration SHUTDOWN_TIMEOUT = Duration.ofSeconds(30);

    private final SpigotServerLifecycleManager lifecycle;
    private final RunningSpigotServer server;
    private final RunWorkspace workspace;
    private final boolean keepRuns;

    private JConomyTestServer(SpigotServerLifecycleManager lifecycle, RunningSpigotServer server, RunWorkspace workspace, boolean keepRuns) {
        this.lifecycle = lifecycle;
        this.server = server;
        this.workspace = workspace;
        this.keepRuns = keepRuns;
    }

    /**
     * Starts describing a server.
     *
     * @param testId names the server's workspace directory; an existing workspace with this name is replaced
     * @return a builder for the server
     */
    public static Builder builder(String testId) {
        return new Builder(testId);
    }

    /**
     * Runs a console command on the server over RCON.
     *
     * @param command the command, without a leading slash
     * @return the command's output
     * @throws IllegalStateException if the command could not be delivered
     */
    public String execute(String command) {
        CommandResult result = server.commands().execute(command);
        if (!result.delivered()) {
            throw new IllegalStateException("RCON did not deliver '" + command + "': " + result.output());
        }
        return result.output();
    }

    /**
     * Returns JConomy's data folder in the server's workspace, {@code plugins/JConomy}.
     * Read files in it after {@link #stop()}, so that JConomy has written everything.
     *
     * @return the data folder
     */
    public Path pluginDataFolder() {
        return workspace.runDirectory().resolve(RunWorkspace.JCONOMY_DATA_FOLDER);
    }

    /**
     * Stops the server gracefully and removes its container. The workspace stays until {@link #deleteWorkspace()}.
     */
    public void stop() {
        lifecycle.stop(server);
    }

    /**
     * Deletes the server's workspace, unless {@code -Dharness.integration.keepRuns=true} is set.
     * Call it only after the test's assertions passed, so that a failed run's workspace is kept for inspection.
     */
    public void deleteWorkspace() {
        RunWorkspaceCleanup.cleanup(workspace.runDirectory(), keepRuns, true);
    }

    /**
     * Describes a {@link JConomyTestServer} to start.
     */
    public static final class Builder {

        private final String testId;
        private Path jconomyJar;
        private List<String> knownPlayers = List.of();
        private List<Path> extensionJars = List.of();
        private Optional<String> jconomyConfig = Optional.empty();
        private Optional<String> dockerNetwork = Optional.empty();

        private Builder(String testId) {
            this.testId = Objects.requireNonNull(testId, "testId");
        }

        /**
         * Sets the JConomy plugin jar to install. Required.
         *
         * @param jconomyJar path to the JConomy jar
         * @return this builder
         */
        public Builder jconomyJar(Path jconomyJar) {
            this.jconomyJar = Objects.requireNonNull(jconomyJar, "jconomyJar");
            return this;
        }

        /**
         * Sets the players the server knows as having joined before, so that commands can resolve them by name.
         *
         * @param knownPlayers player names
         * @return this builder
         */
        public Builder knownPlayers(String... knownPlayers) {
            this.knownPlayers = List.of(knownPlayers);
            return this;
        }

        /**
         * Sets the JConomy extension jars to install into {@code plugins/JConomy/extensions/}, where JConomy
         * loads them at startup.
         *
         * @param extensionJars paths to the extension jars
         * @return this builder
         */
        public Builder extensionJars(Path... extensionJars) {
            this.extensionJars = List.of(extensionJars);
            return this;
        }

        /**
         * Sets the content of JConomy's {@code config.yml} before the server starts, for example an extension's
         * settings. Keys left out keep JConomy's defaults. Without this, JConomy writes its default config.
         *
         * @param yaml the YAML to write to {@code plugins/JConomy/config.yml}
         * @return this builder
         */
        public Builder jconomyConfig(String yaml) {
            this.jconomyConfig = Optional.of(yaml);
            return this;
        }

        /**
         * Runs the server's container on a Docker network the test created, so that JConomy and its extensions
         * reach the test's other containers on that network by their network aliases, for example a database.
         * The server keeps publishing RCON to the host.
         *
         * @param dockerNetwork the network's name or id, for example a Testcontainers {@code Network}'s
         *                      {@code getId()}
         * @return this builder
         */
        public Builder dockerNetwork(String dockerNetwork) {
            this.dockerNetwork = Optional.of(dockerNetwork);
            return this;
        }

        /**
         * Prepares the workspace, starts the server with VaultUnlocked and JConomy installed, and waits until
         * it accepts commands. The first start for a Spigot version builds Spigot with BuildTools, which can take
         * many minutes.
         *
         * @return the running server
         * @throws IllegalStateException if the JConomy jar or an extension jar is missing, Docker is unavailable,
         *                               or the server does not start
         */
        public JConomyTestServer start() {
            Objects.requireNonNull(jconomyJar, "jconomyJar");
            if (!Files.exists(jconomyJar)) {
                throw new IllegalStateException("JConomy jar not found: " + jconomyJar);
            }
            for (Path extensionJar : extensionJars) {
                if (!Files.exists(extensionJar)) {
                    throw new IllegalStateException("Extension jar not found: " + extensionJar);
                }
            }

            SpigotIntegrationSettings settings = SpigotIntegrationSettings.fromSystem();
            DefaultProcessRunner processRunner = new DefaultProcessRunner();
            DockerPreflight.verifyDockerAvailable(processRunner);

            ArtifactLockManifest manifest = loadManifest();
            Path buildContext = new RuntimeImageBuildContext(settings.cacheRoot().resolve("docker/runtime")).prepare();
            new RuntimeImageManager(new ProcessDockerClient(buildContext))
                    .ensureImage(settings.dockerImageName(), false);

            Path spigotJar = SpigotArtifactCacheManager.fromManifest(
                    settings.cacheRoot(),
                    manifest,
                    new HttpArtifactFetcher(),
                    new DockerBuildToolsSpigotJarBuilder(processRunner, settings.dockerImageName(), settings.buildToolsTimeout())
            ).ensureSpigotJar();
            Path vaultJar = new PluginJarCache(settings.cacheRoot(), new HttpArtifactFetcher())
                    .ensure(List.of(manifest.plugin(VAULT_PLUGIN)))
                    .get(0);

            RunWorkspace workspace = new RunWorkspaceManager(settings.runRoot()).createWorkspace(new RunWorkspaceRequest(
                    testId,
                    spigotJar,
                    List.of(vaultJar, jconomyJar),
                    extensionJars,
                    knownPlayers,
                    jconomyConfig,
                    List.of()
            ));

            SpigotServerLifecycleManager lifecycle = new SpigotServerLifecycleManager(
                    settings.dockerImageName(),
                    RunWorkspace.RCON_PASSWORD,
                    STARTUP_TIMEOUT,
                    SHUTDOWN_TIMEOUT
            );
            return new JConomyTestServer(lifecycle, lifecycle.start(workspace, dockerNetwork), workspace, settings.keepRuns());
        }

        private static ArtifactLockManifest loadManifest() {
            ArtifactLockManifest manifest = ArtifactLockManifestLoader.loadFromResource(LOCK_RESOURCE);
            if (manifest.buildTools().sha256().contains("REPLACE_WITH_REAL_SHA256")) {
                throw new IllegalStateException("artifacts-lock.json must contain a real BuildTools SHA-256 before running integration tests.");
            }
            return manifest;
        }
    }
}
