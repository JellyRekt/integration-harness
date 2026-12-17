package org.jconomy.extension.testing;

import org.testcontainers.containers.GenericContainer;

record RunningSpigotServer(
        GenericContainer<?> container,
        CommandExecutor commands
) {
}
