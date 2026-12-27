package com.jellyrekt.integrationharness;

import java.util.Objects;

record SeedFile(PathUnderPlugins destination, String content) {

    SeedFile {
        Objects.requireNonNull(destination, "destination");
        Objects.requireNonNull(content, "content");
    }

    SeedFile(String pathUnderPlugins, String content) {
        this(new PathUnderPlugins(pathUnderPlugins), content);
    }
}
