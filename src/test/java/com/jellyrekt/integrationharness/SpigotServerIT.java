package com.jellyrekt.integrationharness;

import com.jellyrekt.integrationharness.probe.DisablingProbePlugin;
import com.jellyrekt.integrationharness.probe.ProbePlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.Container;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfSystemProperty(named = "harness.integration.spigot", matches = "true")
class SpigotServerIT {

    private static final String GREETING = "hello from the seed";
    private static final String EXTENSION_JAR = "extensions/my-extension.jar";
    private static final String EXTENSION_ENTRY = "extension.txt";
    private static final String EXTENSION_CONTENT = "hello from the extension";
    private static final String NEIGHBOUR_IMAGE = "nginx:1.27-alpine";
    private static final String NEIGHBOUR_ALIAS = "neighbour";
    private static final int NEIGHBOUR_PORT = 80;

    @TempDir
    Path tempDir;

    @Test
    void runsSuppliedPluginJarsNextToALockedPlugin() throws IOException {
        TestServer server = TestServer.builder("harness-probe")
                .pluginJars(ProbePluginJar.build(tempDir), ProbePluginJar.buildDisabling(tempDir))
                .plugins("VaultUnlocked")
                .seedFile(ProbePlugin.NAME + "/" + ProbePlugin.GREETING_FILE, GREETING)
                .start();
        try {
            assertOutputContains(server, ProbePlugin.COMMAND, "probe read: " + GREETING);
            assertTrue(server.isPluginEnabled(ProbePlugin.NAME));
            assertTrue(server.isPluginEnabled("Vault"));
            assertFalse(server.isPluginEnabled(DisablingProbePlugin.NAME));
            assertTrue(server.serverLog().contains("[" + DisablingProbePlugin.NAME + "] " + DisablingProbePlugin.REASON),
                    server::serverLog);
        } finally {
            server.stop();
        }

        assertEquals(GREETING, Files.readString(server.pluginDataFolder(ProbePlugin.NAME).resolve(ProbePlugin.GREETING_FILE)));
        server.deleteWorkspace();
    }

    @Test
    void sharesTheTestsDockerNetwork() throws IOException, InterruptedException {
        try (Network network = Network.newNetwork();
                GenericContainer<?> neighbour = new GenericContainer<>(DockerImageName.parse(NEIGHBOUR_IMAGE))
                        .withNetwork(network)
                        .withNetworkAliases(NEIGHBOUR_ALIAS)) {
            neighbour.start();

            TestServer server = TestServer.builder("harness-network")
                    .pluginJar(ProbePluginJar.build(tempDir))
                    .dockerNetwork(network.getId())
                    .start();
            try {
                assertOutputContains(server, ProbePlugin.REACH_COMMAND + " " + NEIGHBOUR_ALIAS + " " + NEIGHBOUR_PORT,
                        "probe reached " + NEIGHBOUR_ALIAS + ":" + NEIGHBOUR_PORT);
                Container.ExecResult reachServer = neighbour.execInContainer(
                        "nc", "-z", "-w", "5", server.networkAlias(), String.valueOf(RunWorkspace.CONTAINER_RCON_PORT));
                assertEquals(0, reachServer.getExitCode(), reachServer::getStderr);
            } finally {
                server.stop();
            }
            server.deleteWorkspace();
        }
    }

    @Test
    void copiesAJarIntoASubfolderOfAPluginsDataFolder() throws IOException {
        TestServer server = TestServer.builder("harness-copied-jar")
                .pluginJar(ProbePluginJar.build(tempDir))
                .copyFile(buildExtensionJar(), ProbePlugin.NAME + "/" + EXTENSION_JAR)
                .start();
        try {
            assertOutputContains(server, ProbePlugin.OPEN_JAR_COMMAND + " " + EXTENSION_JAR + " " + EXTENSION_ENTRY,
                    "probe read " + EXTENSION_ENTRY + " in " + EXTENSION_JAR + ": " + EXTENSION_CONTENT);
        } finally {
            server.stop();
        }
        server.deleteWorkspace();
    }

    private Path buildExtensionJar() throws IOException {
        Path jar = tempDir.resolve("built-extension.jar");
        try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry(EXTENSION_ENTRY));
            output.write(EXTENSION_CONTENT.getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }
        return jar;
    }

    private static void assertOutputContains(TestServer server, String command, String expected) {
        String output = server.execute(command);
        assertTrue(output.contains(expected), () -> "'" + command + "' answered: " + output);
    }
}
