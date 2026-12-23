package com.jellyrekt.integrationharness;

import com.jellyrekt.integrationharness.probe.DisablingProbePlugin;
import com.jellyrekt.integrationharness.probe.ProbePlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfSystemProperty(named = "harness.integration.spigot", matches = "true")
class SpigotServerIT {

    private static final String GREETING = "hello from the seed";

    @TempDir
    Path tempDir;

    @Test
    void runsThePluginUnderTestNextToALockedPlugin() throws IOException {
        Path pluginJar = ProbePluginJar.build(tempDir);

        TestServer server = TestServer.builder("harness-probe")
                .pluginJar(pluginJar)
                .plugins("VaultUnlocked")
                .seedFile(ProbePlugin.NAME + "/" + ProbePlugin.GREETING_FILE, GREETING)
                .start();
        try {
            assertOutputContains(server, ProbePlugin.COMMAND, "probe read: " + GREETING);
            assertOutputContains(server, "plugins", "Vault");
            assertTrue(server.isPluginEnabled(ProbePlugin.NAME));
            assertTrue(server.isPluginEnabled("Vault"));
        } finally {
            server.stop();
        }

        assertEquals(GREETING, Files.readString(server.pluginDataFolder(ProbePlugin.NAME).resolve(ProbePlugin.GREETING_FILE)));
        server.deleteWorkspace();
    }

    @Test
    void reportsAPluginThatDisabledItselfAndWhatItLogged() {
        TestServer server = TestServer.builder("harness-disabling-probe")
                .pluginJar(ProbePluginJar.buildDisabling(tempDir))
                .start();
        try {
            assertFalse(server.isPluginEnabled(DisablingProbePlugin.NAME));
            assertTrue(server.serverLog().contains("[" + DisablingProbePlugin.NAME + "] " + DisablingProbePlugin.REASON),
                    server::serverLog);
        } finally {
            server.stop();
        }
        server.deleteWorkspace();
    }

    private static void assertOutputContains(TestServer server, String command, String expected) {
        String output = server.execute(command);
        assertTrue(output.contains(expected), () -> "'" + command + "' answered: " + output);
    }
}
