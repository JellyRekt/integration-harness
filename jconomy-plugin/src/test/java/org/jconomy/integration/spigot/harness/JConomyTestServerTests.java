package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JConomyTestServerTests {

    @TempDir
    Path tempDir;

    @Test
    void startFailsBeforeUsingDockerWhenTheJConomyJarIsMissing() {
        Path missingJar = tempDir.resolve("JConomy.jar");

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> JConomyTestServer.builder("missing-jar").jconomyJar(missingJar).start()
        );

        assertEquals("JConomy jar not found: " + missingJar, error.getMessage());
    }
}
