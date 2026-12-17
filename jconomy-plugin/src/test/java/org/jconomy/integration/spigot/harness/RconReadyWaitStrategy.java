package org.jconomy.integration.spigot.harness;

import org.testcontainers.containers.ContainerLaunchException;
import org.testcontainers.containers.wait.strategy.AbstractWaitStrategy;

import java.time.Duration;
import java.util.Objects;

class RconReadyWaitStrategy extends AbstractWaitStrategy {

    private static final String READY_MARKER = "RCON running on ";

    private final Duration pollInterval;

    RconReadyWaitStrategy(Duration pollInterval) {
        this.pollInterval = Objects.requireNonNull(pollInterval, "pollInterval");
    }

    @Override
    protected void waitUntilReady() {
        long deadline = System.nanoTime() + startupTimeout.toNanos();
        while (!waitStrategyTarget.getLogs().contains(READY_MARKER)) {
            if (!waitStrategyTarget.isRunning()) {
                throw new ContainerLaunchException("Spigot container exited before readiness was reached.");
            }
            if (System.nanoTime() >= deadline) {
                throw new ContainerLaunchException("Startup timeout exceeded while waiting for Spigot readiness.");
            }
            pause();
        }
    }

    private void pause() {
        try {
            Thread.sleep(pollInterval.toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ContainerLaunchException("Interrupted while waiting for Spigot readiness.", exception);
        }
    }
}
