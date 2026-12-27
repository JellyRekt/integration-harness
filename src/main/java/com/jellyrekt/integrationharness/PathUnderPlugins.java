package com.jellyrekt.integrationharness;

import java.nio.file.Path;
import java.util.Objects;

record PathUnderPlugins(Path value) {

    PathUnderPlugins {
        Objects.requireNonNull(value, "value");
        if (leavesPlugins(value)) {
            throw new IllegalArgumentException("Path must stay under plugins/: " + value);
        }
    }

    PathUnderPlugins(String pathUnderPlugins) {
        this(Path.of(Objects.requireNonNull(pathUnderPlugins, "pathUnderPlugins")));
    }

    private static boolean leavesPlugins(Path path) {
        Path normalized = path.normalize();
        return path.toString().isBlank()
                || path.getRoot() != null
                || normalized.toString().isEmpty()
                || normalized.startsWith("..");
    }
}
