package org.jconomy.integration.spigot.harness;

import org.testcontainers.containers.GenericContainer;

record RunningSpigotServer(
        GenericContainer<?> container,
        CommandExecutor commands
) {
}
