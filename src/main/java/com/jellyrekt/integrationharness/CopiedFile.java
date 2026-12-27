package com.jellyrekt.integrationharness;

import java.nio.file.Path;
import java.util.Objects;

record CopiedFile(Path source, PathUnderPlugins destination) {

    CopiedFile {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(destination, "destination");
    }

    CopiedFile(Path source, String pathUnderPlugins) {
        this(source, new PathUnderPlugins(pathUnderPlugins));
    }
}
