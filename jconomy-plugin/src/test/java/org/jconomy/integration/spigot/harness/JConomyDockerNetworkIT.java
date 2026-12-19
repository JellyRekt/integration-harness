package org.jconomy.integration.spigot.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.utility.DockerImageName;

import org.jconomy.extension.testing.JConomyTestServer;

@EnabledIfSystemProperty(named = "jconomy.integration.spigot", matches = "true")
class JConomyDockerNetworkIT {

    private static final String PEER_ALIAS = "peer";
    private static final int PEER_PORT = 80;

    @Test
    void anExtensionReachesATestContainerByItsNetworkAlias() {
        Path extensionJar = ExtensionJar.build(
                Path.of("target", "test-extensions", "reachability.jar"), ReachabilityExtension.class);

        try (Network network = Network.newNetwork();
             GenericContainer<?> peer = new GenericContainer<>(DockerImageName.parse("nginx:1.27-alpine"))
                     .withNetwork(network)
                     .withNetworkAliases(PEER_ALIAS)
                     .withExposedPorts(PEER_PORT)) {
            peer.start();

            JConomyTestServer server = JConomyTestServer.builder("jconomy-docker-network")
                    .jconomyJar(Path.of(System.getProperty("jconomy.plugin.jar")))
                    .extensionJars(extensionJar)
                    .dockerNetwork(network.getId())
                    .jconomyConfig("""
                            test-extension:
                              target:
                                host: %s
                                port: %d
                            """.formatted(PEER_ALIAS, PEER_PORT))
                    .start();
            server.stop();

            var config = YamlConfiguration.loadConfiguration(server.pluginDataFolder().resolve("config.yml").toFile());
            assertEquals(ReachabilityExtension.REACHED, config.getString(ReachabilityExtension.RESULT_KEY));

            server.deleteWorkspace();
        }
    }
}
