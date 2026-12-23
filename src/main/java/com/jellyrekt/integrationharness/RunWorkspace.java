package com.jellyrekt.integrationharness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

record RunWorkspace(Path runDirectory) {

    static final int CONTAINER_RCON_PORT = 25575;
    static final String RCON_PASSWORD = "test-password";

    String serverLog() {
        Path log = runDirectory.resolve("logs/latest.log");
        try {
            return Files.readString(log);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to read the server log: " + log, exception);
        }
    }
}
