package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProcessDockerClientTests {

    private static final Path BUILD_CONTEXT = Path.of("runtime-build-context");

    @Test
    void buildImageBuildsFromTheRuntimeImageDirectory() {
        List<List<String>> commands = new ArrayList<>();
        var client = new ProcessDockerClient(BUILD_CONTEXT, command -> {
            commands.add(command);
            return 0;
        });

        client.buildImage("runtime:image");

        assertEquals(
                List.of("docker", "build", "-t", "runtime:image", BUILD_CONTEXT.toAbsolutePath().toString()),
                commands.getFirst());
    }

    @Test
    void buildImageFailsWhenDockerBuildFails() {
        var client = new ProcessDockerClient(BUILD_CONTEXT, command -> 1);

        assertThrows(IllegalStateException.class, () -> client.buildImage("runtime:image"));
    }
}
