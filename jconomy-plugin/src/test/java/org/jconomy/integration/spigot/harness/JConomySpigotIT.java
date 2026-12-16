package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfSystemProperty(named = "jconomy.integration.spigot", matches = "true")
class JConomySpigotIT {

    @Test
    void runsBasicJConomyFlowAgainstSpigotServer() {
        SpigotIntegrationSettings settings = SpigotIntegrationSettings.fromSystem();
        DefaultProcessRunner processRunner = new DefaultProcessRunner();
        assertTrue(Boolean.getBoolean("jconomy.integration.spigot"));
        boolean success = false;

        DockerPreflight.verifyDockerAvailable(processRunner);

        ArtifactLockManifest manifest = ArtifactLockManifestLoader.loadFromResource("integration/spigot/artifacts-lock.json");
        if (manifest.buildTools().sha256().contains("REPLACE_WITH_REAL_SHA256")) {
            throw new IllegalStateException("artifacts-lock.json must contain a real BuildTools SHA-256 before running integration tests.");
        }

        RuntimeImageManager imageManager = new RuntimeImageManager(new ProcessDockerClient(Path.of("src/test/docker")));
        imageManager.ensureImage(settings.dockerImageName(), false);

        SpigotArtifactCacheManager cacheManager = SpigotArtifactCacheManager.fromManifest(
                settings.cacheRoot(),
                manifest,
                new HttpArtifactFetcher(),
                new DockerBuildToolsSpigotJarBuilder(processRunner, settings.dockerImageName(), settings.buildToolsTimeout())
        );
        Path spigotJar = cacheManager.ensureSpigotJar();

        Path pluginJar = Path.of("target", "JConomy-1.0-SNAPSHOT.jar");
        if (!Files.exists(pluginJar)) {
            throw new IllegalStateException("Expected plugin artifact is missing: " + pluginJar);
        }
        Path vaultJar = new PluginJarCache(settings.cacheRoot(), new HttpArtifactFetcher())
                .ensure(List.of(manifest.plugin("VaultUnlocked")))
                .getFirst();

        RunWorkspaceManager workspaceManager = new RunWorkspaceManager(settings.runRoot(), new SystemPortAllocator());
        RunWorkspace workspace = workspaceManager.createWorkspace(new RunWorkspaceRequest(
                "jconomy-spigot-basic",
                spigotJar,
                List.of(vaultJar, pluginJar),
                List.of("Alice", "Bob")
        ));

        RconCommandExecutor rcon = new RconCommandExecutor("127.0.0.1", workspace.rconPort(), "test-password", Duration.ofSeconds(5));
        SpigotServerLifecycleManager lifecycle = new SpigotServerLifecycleManager(
            new DockerContainerRuntime(processRunner),
                rcon,
                settings.dockerImageName(),
                Duration.ofMinutes(2),
                Duration.ofSeconds(30),
                Duration.ofMillis(250)
        );

        RunningSpigotServer server = lifecycle.start(workspace);
        try {
            assertOutputContains(rcon, "jconomy account create Alice", "Created account for Alice");
            assertOutputContains(rcon, "jconomy account create Bob", "Created account for Bob");
            assertOutputContains(rcon, "jconomy balance add Alice gold 100", "Added 100 gold to Alice");
            assertOutputContains(rcon, "jconomy balance get Alice gold", "Alice's gold balance: 100");
            assertOutputContains(rcon, "jconomy account create Mallory", "Unknown player: Mallory");
        } finally {
            lifecycle.stop(server);
        }

        Path database = workspace.runDirectory().resolve("plugins/JConomy/jconomy.db");
        assertTrue(Files.exists(database));
        JConomyDatabaseAssertions.assertAccountExists(database, "Alice");
        JConomyDatabaseAssertions.assertAccountExists(database, "Bob");
        JConomyDatabaseAssertions.assertAccountMissing(database, "Mallory");
        JConomyDatabaseAssertions.assertBalance(database, "Alice", "world", "gold", new BigDecimal("100"));
        success = true;

        RunWorkspaceCleanup.cleanup(workspace.runDirectory(), settings.keepRuns(), success);
    }

    private static void assertOutputContains(CommandExecutor rcon, String command, String expected) {
        CommandResult result = rcon.execute(command);
        assertTrue(result.delivered(), () -> "RCON did not deliver '" + command + "': " + result.output());
        assertTrue(result.output().contains(expected), () -> "'" + command + "' answered: " + result.output());
    }
}
