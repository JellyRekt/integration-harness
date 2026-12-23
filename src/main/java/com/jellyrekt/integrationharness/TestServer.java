package com.jellyrekt.integrationharness;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A Spigot server running in Docker, for integration tests of a Bukkit plugin.
 *
 * <p>Each server gets a fresh workspace under the run root ({@code -Dharness.integration.runRoot},
 * default {@code target/integration-runs}). The Spigot jar and pinned plugins are cached under the cache root
 * ({@code -Djellyrekt.test.cache}, {@code JELLYREKT_TEST_CACHE}, default {@code ~/.jellyrekt/test-cache}).
 * Docker must be running.
 *
 * <pre>{@code
 * TestServer server = TestServer.builder("my-test")
 *         .pluginJar(pluginJar)
 *         .plugins("VaultUnlocked")
 *         .knownPlayers("Alice")
 *         .seedFile("MyPlugin/config.yml", "rate: 2\n")
 *         .start();
 * try {
 *     server.execute("myplugin pay Alice 10");
 * } finally {
 *     server.stop();
 * }
 * // assert on files under server.pluginDataFolder("MyPlugin")
 * server.deleteWorkspace();
 * }</pre>
 */
public final class TestServer {

    private static final String LOCK_RESOURCE = "integration/spigot/artifacts-lock.json";
    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(2);
    private static final Duration SHUTDOWN_TIMEOUT = Duration.ofSeconds(30);

    private final SpigotServerLifecycleManager lifecycle;
    private final RunningSpigotServer server;
    private final RunWorkspace workspace;
    private final boolean keepRuns;

    private TestServer(SpigotServerLifecycleManager lifecycle, RunningSpigotServer server, RunWorkspace workspace, boolean keepRuns) {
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
     * Tells whether a plugin is enabled, from the server's {@code plugins} command, which lists enabled plugins
     * in green and disabled ones in red.
     *
     * @param pluginName the plugin's name, as its {@code plugin.yml} declares it
     * @return {@code true} if the plugin is enabled; {@code false} if it is disabled, for example because it
     *         disabled itself during startup, or if the server did not load it at all
     * @throws IllegalStateException if the command could not be delivered
     */
    public boolean isPluginEnabled(String pluginName) {
        return new PluginsCommandOutput(execute("plugins")).isEnabled(pluginName);
    }

    /**
     * Returns the server's log so far, {@code logs/latest.log}, for example to assert on why a plugin disabled
     * itself.
     *
     * @return the log's content
     * @throws IllegalStateException if the log cannot be read
     */
    public String serverLog() {
        return workspace.serverLog();
    }

    /**
     * Returns a plugin's data folder in the server's workspace, {@code plugins/<pluginName>}.
     * Read files in it after {@link #stop()}, so that the plugin has written everything.
     *
     * @param pluginName the plugin's name, as its {@code plugin.yml} declares it
     * @return the data folder
     */
    public Path pluginDataFolder(String pluginName) {
        return workspace.runDirectory().resolve("plugins").resolve(pluginName);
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
     * Describes a {@link TestServer} to start.
     */
    public static final class Builder {

        private final String testId;
        private Path pluginJar;
        private List<String> plugins = List.of();
        private List<String> knownPlayers = List.of();
        private final List<SeedFile> seedFiles = new ArrayList<>();

        private Builder(String testId) {
            this.testId = Objects.requireNonNull(testId, "testId");
        }

        /**
         * Sets the jar of the plugin under test, installed into {@code plugins/}. Required.
         *
         * @param pluginJar path to the plugin jar
         * @return this builder
         */
        public Builder pluginJar(Path pluginJar) {
            this.pluginJar = Objects.requireNonNull(pluginJar, "pluginJar");
            return this;
        }

        /**
         * Sets other plugins to install, by their names in the artifact lock.
         *
         * @param plugins plugin names, as the lock's {@code plugins[].name} gives them
         * @return this builder
         */
        public Builder plugins(String... plugins) {
            this.plugins = List.of(plugins);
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
         * Writes a file into the server's {@code plugins/} directory before the server starts, for example a
         * plugin's {@code config.yml}.
         *
         * @param pathUnderPlugins the file's path relative to {@code plugins/}, for example
         *                         {@code MyPlugin/config.yml}
         * @param content          the file's content
         * @return this builder
         * @throws IllegalArgumentException if the path is absolute or leaves {@code plugins/}
         */
        public Builder seedFile(String pathUnderPlugins, String content) {
            seedFiles.add(new SeedFile(pathUnderPlugins, content));
            return this;
        }

        /**
         * Prepares the workspace, starts the server with the plugin under test and the named plugins installed,
         * and waits until it accepts commands. The first start for a Spigot version builds Spigot with BuildTools,
         * which can take many minutes.
         *
         * @return the running server
         * @throws IllegalStateException if the plugin jar is missing, a named plugin is not in the artifact lock,
         *                               Docker is unavailable, or the server does not start
         */
        public TestServer start() {
            Objects.requireNonNull(pluginJar, "pluginJar");
            if (!Files.exists(pluginJar)) {
                throw new IllegalStateException("Plugin jar not found: " + pluginJar);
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
            List<Path> pluginJars = new ArrayList<>(new PluginJarCache(settings.cacheRoot(), new HttpArtifactFetcher())
                    .ensure(plugins.stream().map(manifest::plugin).toList()));
            pluginJars.add(pluginJar);

            RunWorkspace workspace = new RunWorkspaceManager(settings.runRoot()).createWorkspace(new RunWorkspaceRequest(
                    testId,
                    spigotJar,
                    pluginJars,
                    knownPlayers,
                    List.copyOf(seedFiles)
            ));

            SpigotServerLifecycleManager lifecycle = new SpigotServerLifecycleManager(
                    settings.dockerImageName(),
                    RunWorkspace.RCON_PASSWORD,
                    STARTUP_TIMEOUT,
                    SHUTDOWN_TIMEOUT
            );
            return new TestServer(lifecycle, lifecycle.start(workspace), workspace, settings.keepRuns());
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
