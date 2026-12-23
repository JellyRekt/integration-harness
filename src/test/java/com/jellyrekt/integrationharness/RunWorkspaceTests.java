package com.jellyrekt.integrationharness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RunWorkspaceTests {

    @TempDir
    Path runDirectory;

    @Test
    void serverLogReadsTheLatestLog() throws IOException {
        Files.createDirectories(runDirectory.resolve("logs"));
        Files.writeString(runDirectory.resolve("logs/latest.log"), "[Server thread/INFO]: Done\n");

        assertEquals("[Server thread/INFO]: Done\n", new RunWorkspace(runDirectory).serverLog());
    }

    @Test
    void serverLogFailsNamingTheLogWhenTheServerHasNotWrittenIt() {
        Path log = runDirectory.resolve("logs/latest.log");

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> new RunWorkspace(runDirectory).serverLog());

        assertEquals("Failed to read the server log: " + log, error.getMessage());
    }
}
