package org.jconomy.integration.spigot.harness;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;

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

    public static Builder builder(String testId) {
        return new Builder(testId);
    }

    public String execute(String command) {
        CommandResult result = server.commands().execute(command);
        if (!result.delivered()) {
            throw new IllegalStateException("RCON did not deliver '" + command + "': " + result.output());
        }
        return result.output();
    }

    public Path pluginDataFolder() {
        return workspace.runDirectory().resolve("plugins/JConomy");
    }

    public void stop() {
        lifecycle.stop(server);
    }

    public void deleteWorkspace() {
        RunWorkspaceCleanup.cleanup(workspace.runDirectory(), keepRuns, true);
    }

    public static final class Builder {

        private final String testId;
        private Path jconomyJar;
        private List<String> knownPlayers = List.of();

        private Builder(String testId) {
            this.testId = Objects.requireNonNull(testId, "testId");
        }

        public Builder jconomyJar(Path jconomyJar) {
            this.jconomyJar = Objects.requireNonNull(jconomyJar, "jconomyJar");
            return this;
        }

        public Builder knownPlayers(String... knownPlayers) {
            this.knownPlayers = List.of(knownPlayers);
            return this;
        }

        public JConomyTestServer start() {
            Objects.requireNonNull(jconomyJar, "jconomyJar");
            if (!Files.exists(jconomyJar)) {
                throw new IllegalStateException("JConomy jar not found: " + jconomyJar);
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
                    .getFirst();

            RunWorkspace workspace = new RunWorkspaceManager(settings.runRoot()).createWorkspace(new RunWorkspaceRequest(
                    testId,
                    spigotJar,
                    List.of(vaultJar, jconomyJar),
                    knownPlayers
            ));

            SpigotServerLifecycleManager lifecycle = new SpigotServerLifecycleManager(
                    settings.dockerImageName(),
                    RunWorkspace.RCON_PASSWORD,
                    STARTUP_TIMEOUT,
                    SHUTDOWN_TIMEOUT
            );
            return new JConomyTestServer(lifecycle, lifecycle.start(workspace), workspace, settings.keepRuns());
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
