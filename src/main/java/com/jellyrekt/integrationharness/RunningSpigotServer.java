package com.jellyrekt.integrationharness;

import org.testcontainers.containers.GenericContainer;

import java.util.Optional;

record RunningSpigotServer(
        GenericContainer<?> container,
        CommandExecutor commands,
        Optional<String> networkAlias
) {
}
