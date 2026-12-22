package com.jellyrekt.integrationharness;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ArtifactLockManifestTests {

    @Test
    void loadFromResourceReadsPinnedBuildToolsAndSpigotMetadata() {
        ArtifactLockManifest manifest = ArtifactLockManifestLoader.loadFromResource("integration/spigot/artifacts-lock.json");

        assertEquals("b203", manifest.buildTools().version());
        assertEquals(
                "https://github.com/SpigotMC/BuildTools/releases/download/build/b203/BuildTools.jar",
                manifest.buildTools().url()
        );
        assertEquals("6b3bf3238be93f5fbb34312cf3451e749247689aa1936d705c4531b5533e5a5f", manifest.buildTools().sha256());
        assertEquals("1.21.8", manifest.spigot().version());
        assertEquals("1.21.8", manifest.spigot().buildToolsRevision());
        assertEquals(
                List.of(new ArtifactLockManifest.PluginArtifact(
                        "VaultUnlocked",
                        "2.21.0",
                        "https://github.com/TheNewEconomy/VaultUnlocked/releases/download/2.21.0/VaultUnlocked-2.21.0.jar",
                        "4e9fcae67e4fc8253d8025fe82a31ae847b27fff680dcbb29c5af1f7ec9410d3")),
                manifest.plugins());
    }

    @Test
    void loadFromResourceNamesTheMissingLock() {
        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> ArtifactLockManifestLoader.loadFromResource("integration/spigot/missing-lock.json")
        );

        assertEquals(
                "Artifact lock not found on the test classpath: integration/spigot/missing-lock.json"
                        + " (put it in src/test/resources/integration/spigot/missing-lock.json)",
                error.getMessage());
    }

    @Test
    void verifySha256ThrowsWhenChecksumDoesNotMatch() throws Exception {
        Path file = Files.createTempFile("checksum-mismatch", ".txt");
        Files.writeString(file, "abc", StandardCharsets.UTF_8);

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> Sha256Verifier.verify(file, "deadbeef")
        );

        assertEquals("SHA-256 mismatch for " + file, error.getMessage());
    }

    @Test
    void verifySha256PassesWhenChecksumMatches() throws Exception {
        Path file = Files.createTempFile("checksum-match", ".txt");
        Files.writeString(file, "abc", StandardCharsets.UTF_8);

        Sha256Verifier.verify(file, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void pluginReturnsThePinnedPluginWithThatName() {
        var vault = new ArtifactLockManifest.PluginArtifact("VaultUnlocked", "2.21.0", "https://example.test/Vault.jar", "abc");
        var manifest = new ArtifactLockManifest(null, null, List.of(vault));

        assertEquals(vault, manifest.plugin("VaultUnlocked"));
    }

    @Test
    void pluginFailsForAPluginThatIsNotPinned() {
        var manifest = new ArtifactLockManifest(null, null, List.of());

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> manifest.plugin("EssentialsX"));

        assertEquals("Plugin is not pinned in the artifact lock: EssentialsX", error.getMessage());
    }
}
