package com.jellyrekt.integrationharness;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginsCommandOutputTests {

    private static final String OUTPUT = "Plugins (3): §aHarnessProbe§f, §cGoldStandard§f, §aVault\n";

    @Test
    void aPluginListedInGreenIsEnabled() {
        assertTrue(new PluginsCommandOutput(OUTPUT).isEnabled("Vault"));
    }

    @Test
    void aPluginListedInRedIsNotEnabled() {
        assertFalse(new PluginsCommandOutput(OUTPUT).isEnabled("GoldStandard"));
    }

    @Test
    void aPluginThatIsNotListedIsNotEnabled() {
        assertFalse(new PluginsCommandOutput(OUTPUT).isEnabled("Essentials"));
    }

    @Test
    void aNameMatchesOnlyAWholePluginName() {
        assertFalse(new PluginsCommandOutput(OUTPUT).isEnabled("Harness"));
    }
}
