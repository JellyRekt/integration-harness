package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PluginJarCacheTests {

    private static final String URL = "https://example.test/Vault.jar";

    @TempDir
    Path tempDir;

    private final List<String> downloads = new ArrayList<>();

    @Test
    void ensureDownloadsAMissingPluginIntoTheCache() throws IOException {
        var plugin = plugin(sha256Of("vault"));

        List<Path> jars = cache("vault").ensure(List.of(plugin));

        Path expected = tempDir.resolve("plugins/VaultUnlocked/2.21.0/VaultUnlocked-2.21.0.jar");
        assertEquals(List.of(expected), jars);
        assertEquals("vault", Files.readString(expected));
        assertEquals(List.of(URL), downloads);
    }

    @Test
    void ensureReusesACachedPluginWithTheRightChecksum() throws IOException {
        var plugin = plugin(sha256Of("vault"));
        cache("vault").ensure(List.of(plugin));
        downloads.clear();

        cache("vault").ensure(List.of(plugin));

        assertEquals(List.of(), downloads);
    }

    @Test
    void ensureRedownloadsACachedPluginWithTheWrongChecksum() throws IOException {
        var plugin = plugin(sha256Of("vault"));
        Path cached = Files.createDirectories(tempDir.resolve("plugins/VaultUnlocked/2.21.0"))
                .resolve("VaultUnlocked-2.21.0.jar");
        Files.writeString(cached, "corrupt");

        cache("vault").ensure(List.of(plugin));

        assertEquals(List.of(URL), downloads);
        assertEquals("vault", Files.readString(cached));
    }

    @Test
    void ensureFailsWhenTheDownloadDoesNotMatchItsChecksum() {
        var plugin = plugin(sha256Of("vault"));

        assertThrows(IllegalStateException.class, () -> cache("tampered").ensure(List.of(plugin)));
    }

    private PluginJarCache cache(String servedContent) {
        ArtifactFetcher fetcher = (url, destination) -> {
            downloads.add(url);
            try {
                Files.createDirectories(destination.getParent());
                Files.writeString(destination, servedContent);
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        };
        return new PluginJarCache(tempDir, fetcher);
    }

    private static ArtifactLockManifest.PluginArtifact plugin(String sha256) {
        return new ArtifactLockManifest.PluginArtifact("VaultUnlocked", "2.21.0", URL, sha256);
    }

    private String sha256Of(String content) {
        try {
            Path file = Files.writeString(tempDir.resolve("checksum-source.txt"), content);
            String sha256 = Sha256Verifier.compute(file);
            Files.delete(file);
            return sha256;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
