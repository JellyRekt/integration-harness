package com.jellyrekt.integrationharness;

import org.testcontainers.containers.GenericContainer;

record RunningSpigotServer(
        GenericContainer<?> container,
        CommandExecutor commands
) {
}
