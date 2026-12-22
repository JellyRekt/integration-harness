package com.jellyrekt.integrationharness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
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

    @Test
    void startFailsBeforeUsingDockerWhenAnExtensionJarIsMissing() throws Exception {
        Path jconomyJar = Files.writeString(tempDir.resolve("JConomy.jar"), "plugin");
        Path missingExtension = tempDir.resolve("mysql-storage.jar");

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> JConomyTestServer.builder("missing-extension")
                        .jconomyJar(jconomyJar)
                        .extensionJars(missingExtension)
                        .start()
        );

        assertEquals("Extension jar not found: " + missingExtension, error.getMessage());
    }
}
