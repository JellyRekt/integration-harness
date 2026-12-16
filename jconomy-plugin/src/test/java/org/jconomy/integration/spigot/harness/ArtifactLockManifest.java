package org.jconomy.integration.spigot.harness;

import java.util.List;

record ArtifactLockManifest(
        BuildToolsArtifact buildTools,
        SpigotArtifact spigot,
        List<PluginArtifact> plugins
) {

    PluginArtifact plugin(String name) {
        return plugins.stream()
                .filter(plugin -> plugin.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Plugin is not pinned in the artifact lock: " + name));
    }

    record BuildToolsArtifact(
            String version,
            String url,
            String sha256
    ) {
    }

    record SpigotArtifact(
            String version,
            String buildToolsRevision
    ) {
    }

    record PluginArtifact(
            String name,
            String version,
            String url,
            String sha256
    ) {
    }
}
