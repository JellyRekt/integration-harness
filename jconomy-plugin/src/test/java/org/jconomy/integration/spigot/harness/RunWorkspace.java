package org.jconomy.integration.spigot.harness;

import java.nio.file.Path;

record RunWorkspace(Path runDirectory) {

    static final int CONTAINER_RCON_PORT = 25575;
    static final String RCON_PASSWORD = "test-password";
}
