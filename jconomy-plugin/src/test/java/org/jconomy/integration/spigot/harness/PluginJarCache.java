package org.jconomy.integration.spigot.harness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

class PluginJarCache {

    private final Path cacheRoot;
    private final ArtifactFetcher artifactFetcher;

    PluginJarCache(Path cacheRoot, ArtifactFetcher artifactFetcher) {
        this.cacheRoot = Objects.requireNonNull(cacheRoot, "cacheRoot");
        this.artifactFetcher = Objects.requireNonNull(artifactFetcher, "artifactFetcher");
    }

    List<Path> ensure(List<ArtifactLockManifest.PluginArtifact> plugins) {
        return plugins.stream().map(this::ensure).toList();
    }

    private Path ensure(ArtifactLockManifest.PluginArtifact plugin) {
        Path jar = cacheRoot.resolve("plugins")
                .resolve(plugin.name())
                .resolve(plugin.version())
                .resolve(plugin.name() + "-" + plugin.version() + ".jar");

        if (!hasChecksum(jar, plugin.sha256())) {
            artifactFetcher.download(plugin.url(), jar);
            Sha256Verifier.verify(jar, plugin.sha256());
        }

        return jar;
    }

    private static boolean hasChecksum(Path jar, String sha256) {
        if (!Files.exists(jar)) {
            return false;
        }

        try {
            Sha256Verifier.verify(jar, sha256);
            return true;
        } catch (IllegalStateException checksumMismatch) {
            deleteFile(jar);
            return false;
        }
    }

    private static void deleteFile(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to delete file: " + file, exception);
        }
    }
}
