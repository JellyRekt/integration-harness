package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RuntimeImageBuildContextTests {

    @TempDir
    Path tempDir;

    @Test
    void prepareWritesTheBundledDockerfileIntoTheBuildContext() throws IOException {
        Path directory = tempDir.resolve("docker/runtime");

        Path buildContext = new RuntimeImageBuildContext(directory).prepare();

        assertEquals(directory, buildContext);
        assertArrayEquals(bundledDockerfile(), Files.readAllBytes(directory.resolve("Dockerfile")));
    }

    @Test
    void prepareReplacesAStaleDockerfile() throws IOException {
        Path directory = tempDir.resolve("docker/runtime");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("Dockerfile"), "FROM stale");

        new RuntimeImageBuildContext(directory).prepare();

        assertArrayEquals(bundledDockerfile(), Files.readAllBytes(directory.resolve("Dockerfile")));
    }

    private static byte[] bundledDockerfile() throws IOException {
        try (InputStream stream = RuntimeImageBuildContextTests.class.getClassLoader().getResourceAsStream("docker/runtime/Dockerfile")) {
            if (stream == null) {
                throw new IllegalStateException("Bundled Dockerfile is missing");
            }
            return stream.readAllBytes();
        }
    }
}
