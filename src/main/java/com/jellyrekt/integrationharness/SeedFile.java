package com.jellyrekt.integrationharness;

import java.nio.file.Path;
import java.util.Objects;

record SeedFile(Path pathUnderPlugins, String content) {

    SeedFile {
        Objects.requireNonNull(pathUnderPlugins, "pathUnderPlugins");
        Objects.requireNonNull(content, "content");
        if (leavesPlugins(pathUnderPlugins)) {
            throw new IllegalArgumentException("Seed file path must stay under plugins/: " + pathUnderPlugins);
        }
    }

    SeedFile(String pathUnderPlugins, String content) {
        this(Path.of(Objects.requireNonNull(pathUnderPlugins, "pathUnderPlugins")), content);
    }

    private static boolean leavesPlugins(Path path) {
        Path normalized = path.normalize();
        return path.toString().isBlank()
                || path.isAbsolute()
                || normalized.toString().isEmpty()
                || normalized.startsWith("..");
    }
}
