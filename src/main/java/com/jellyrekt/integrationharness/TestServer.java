package com.jellyrekt.integrationharness;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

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
     * Returns the server's alias on the Docker network set with {@link Builder#dockerNetwork(String)}, the
     * hostname by which the test's other containers on that network reach the server.
     *
     * @return the network alias
     * @throws IllegalStateException if the server is not on a test's Docker network
     */
    public String networkAlias() {
        return server.networkAlias().orElseThrow(() -> new IllegalStateException(
                "The server is not on a test's Docker network; set one with Builder.dockerNetwork(String)"));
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
        private List<Path> pluginJars = List.of();
        private List<String> plugins = List.of();
        private List<String> knownPlayers = List.of();
        private final List<SeedFile> seedFiles = new ArrayList<>();
        private final List<CopiedFile> copiedFiles = new ArrayList<>();
        private Optional<String> dockerNetwork = Optional.empty();

        private Builder(String testId) {
            this.testId = Objects.requireNonNull(testId, "testId");
        }

        /**
         * Sets the jar of the plugin under test, installed into {@code plugins/}. Shorthand for
         * {@link #pluginJars(Path...)} with one jar.
         *
         * @param pluginJar path to the plugin jar
         * @return this builder
         */
        public Builder pluginJar(Path pluginJar) {
            return pluginJars(Objects.requireNonNull(pluginJar, "pluginJar"));
        }

        /**
         * Sets the plugin jars the test supplies, installed into {@code plugins/} next to the plugins named with
         * {@link #plugins(String...)}: the plugin under test, and any other jar the test's build produces or
         * resolves, such as a test fixture plugin or a plugin from a Maven repository.
         *
         * <p>To install a Maven artifact, let the build resolve it and pass its path. The
         * {@code maven-dependency-plugin}'s {@code properties} goal sets a property
         * {@code groupId:artifactId:type} to each dependency's path in the local repository, and failsafe passes
         * it to the test as a system property:
         *
         * <pre>{@code
         * <dependency>
         *     <groupId>com.example</groupId>
         *     <artifactId>economy-plugin</artifactId>
         *     <version>1.0.0-SNAPSHOT</version>
         *     <scope>test</scope>
         * </dependency>
         * ...
         * <plugin>
         *     <artifactId>maven-dependency-plugin</artifactId>
         *     <executions>
         *         <execution>
         *             <goals>
         *                 <goal>properties</goal>
         *             </goals>
         *         </execution>
         *     </executions>
         * </plugin>
         * <plugin>
         *     <artifactId>maven-failsafe-plugin</artifactId>
         *     <configuration>
         *         <systemPropertyVariables>
         *             <economyPlugin.jar>${com.example:economy-plugin:jar}</economyPlugin.jar>
         *         </systemPropertyVariables>
         *     </configuration>
         * </plugin>
         * }</pre>
         *
         * <pre>{@code
         * TestServer.builder("my-test")
         *         .pluginJars(Path.of("target/my-plugin.jar"), Path.of(System.getProperty("economyPlugin.jar")))
         *         .start();
         * }</pre>
         *
         * @param pluginJars paths to the plugin jars
         * @return this builder
         */
        public Builder pluginJars(Path... pluginJars) {
            this.pluginJars = List.of(pluginJars);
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
         * Copies a file into the server's {@code plugins/} directory before the server starts, for example a jar
         * that a plugin loads from its data folder. The file is copied unchanged. Call it once for each file.
         *
         * @param source           path to the file to copy
         * @param pathUnderPlugins the copy's path relative to {@code plugins/}, including its file name, for
         *                         example {@code MyPlugin/extensions/my-extension.jar}
         * @return this builder
         * @throws IllegalArgumentException if {@code pathUnderPlugins} is absolute or leaves {@code plugins/}
         */
        public Builder copyFile(Path source, String pathUnderPlugins) {
            copiedFiles.add(new CopiedFile(source, pathUnderPlugins));
            return this;
        }

        /**
         * Runs the server's container on a Docker network the test created, under a network alias that
         * {@link TestServer#networkAlias()} returns. Plugins in the server reach the test's other containers on
         * that network by their hostnames, for example a database, and those containers reach the server by its
         * alias. The server keeps publishing RCON to the host.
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
         * Prepares the workspace, starts the server with the supplied plugin jars and the named plugins installed,
         * and waits until it accepts commands. The first start for a Spigot version builds Spigot with BuildTools,
         * which can take many minutes.
         *
         * @return the running server
         * @throws IllegalStateException if no plugin is set, a plugin jar is missing, a file to copy is missing or is
         *                               not a regular file, a named plugin is not in the artifact lock, Docker is
         *                               unavailable, or the server does not start
         */
        public TestServer start() {
            requirePlugins();
            requireFilesToCopy();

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
            List<Path> installedJars = new ArrayList<>(new PluginJarCache(settings.cacheRoot(), new HttpArtifactFetcher())
                    .ensure(plugins.stream().map(manifest::plugin).toList()));
            installedJars.addAll(pluginJars);

            RunWorkspace workspace = new RunWorkspaceManager(settings.runRoot()).createWorkspace(new RunWorkspaceRequest(
                    testId,
                    spigotJar,
                    installedJars,
                    knownPlayers,
                    List.copyOf(seedFiles),
                    List.copyOf(copiedFiles)
            ));

            SpigotServerLifecycleManager lifecycle = new SpigotServerLifecycleManager(
                    settings.dockerImageName(),
                    RunWorkspace.RCON_PASSWORD,
                    STARTUP_TIMEOUT,
                    SHUTDOWN_TIMEOUT
            );
            return new TestServer(lifecycle, lifecycle.start(workspace, dockerNetwork), workspace, settings.keepRuns());
        }

        private void requirePlugins() {
            if (pluginJars.isEmpty() && plugins.isEmpty()) {
                throw new IllegalStateException("Install at least one plugin with pluginJars(...) or plugins(...)");
            }
            for (Path pluginJar : pluginJars) {
                if (!Files.exists(pluginJar)) {
                    throw new IllegalStateException("Plugin jar not found: " + pluginJar);
                }
            }
        }

        private void requireFilesToCopy() {
            for (CopiedFile copiedFile : copiedFiles) {
                if (!Files.isRegularFile(copiedFile.source())) {
                    throw new IllegalStateException("File to copy is missing or not a regular file: " + copiedFile.source());
                }
            }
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
