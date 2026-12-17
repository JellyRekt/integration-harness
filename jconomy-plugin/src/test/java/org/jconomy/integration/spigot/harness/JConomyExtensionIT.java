package org.jconomy.integration.spigot.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.jconomy.extension.testing.JConomyTestServer;

@EnabledIfSystemProperty(named = "jconomy.integration.spigot", matches = "true")
class JConomyExtensionIT {

    @Test
    void loadsAnInstalledExtensionThatReadsAndWritesSeededConfig() {
        Path extensionJar = ExtensionJar.build(
                Path.of("target", "test-extensions", "config-echo.jar"), ConfigEchoExtension.class);

        JConomyTestServer server = JConomyTestServer.builder("jconomy-extension-config")
                .jconomyJar(Path.of(System.getProperty("jconomy.plugin.jar")))
                .extensionJars(extensionJar)
                .jconomyConfig("""
                        test-extension:
                          seeded: hello
                        """)
                .start();
        server.stop();

        var config = YamlConfiguration.loadConfiguration(server.pluginDataFolder().resolve("config.yml").toFile());
        assertEquals("hello", config.getString(ConfigEchoExtension.SEEN_KEY));

        server.deleteWorkspace();
    }
}
