package org.jconomy.integration.spigot.harness;

import java.nio.file.Path;

record RunWorkspace(
        Path runDirectory,
        int serverPort,
        int rconPort
) {

    static final int CONTAINER_RCON_PORT = 25575;
}
