package org.jconomy.integration.spigot.harness;

import org.jconomy.extension.testing.JConomyTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfSystemProperty(named = "jconomy.integration.spigot", matches = "true")
class JConomySpigotIT {

    @Test
    void runsBasicJConomyFlowAgainstSpigotServer() {
        JConomyTestServer server = JConomyTestServer.builder("jconomy-spigot-basic")
                .jconomyJar(Path.of(System.getProperty("jconomy.plugin.jar")))
                .knownPlayers("Alice", "Bob")
                .start();
        try {
            assertOutputContains(server, "jconomy account create Alice", "Created account for Alice");
            assertOutputContains(server, "jconomy account create Bob", "Created account for Bob");
            assertOutputContains(server, "jconomy balance add Alice gold 100", "Added 100 gold to Alice");
            assertOutputContains(server, "jconomy balance get Alice gold", "Alice's gold balance: 100");
            assertOutputContains(server, "jconomy account create Mallory", "Unknown player: Mallory");
        } finally {
            server.stop();
        }

        Path database = server.pluginDataFolder().resolve("jconomy.db");
        assertTrue(Files.exists(database));
        JConomyDatabaseAssertions.assertAccountExists(database, "Alice");
        JConomyDatabaseAssertions.assertAccountExists(database, "Bob");
        JConomyDatabaseAssertions.assertAccountMissing(database, "Mallory");
        JConomyDatabaseAssertions.assertBalance(database, "Alice", "world", "gold", new BigDecimal("100"));

        server.deleteWorkspace();
    }

    private static void assertOutputContains(JConomyTestServer server, String command, String expected) {
        String output = server.execute(command);
        assertTrue(output.contains(expected), () -> "'" + command + "' answered: " + output);
    }
}
