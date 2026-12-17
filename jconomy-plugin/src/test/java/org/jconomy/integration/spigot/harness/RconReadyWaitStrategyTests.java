package org.jconomy.integration.spigot.harness;

import com.github.dockerjava.api.command.InspectContainerResponse;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.ContainerLaunchException;
import org.testcontainers.containers.wait.strategy.WaitStrategyTarget;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RconReadyWaitStrategyTests {

    @Test
    void waitUntilReadyReturnsOnceRconIsRunning() {
        FakeTarget target = new FakeTarget(true, "[Server thread/INFO]: RCON running on 0.0.0.0:25575\n");

        assertDoesNotThrow(() -> strategy(Duration.ofSeconds(1)).waitUntilReady(target));
    }

    @Test
    void waitUntilReadyFailsAsSoonAsTheContainerExits() {
        FakeTarget target = new FakeTarget(false, "[Server thread/ERROR]: Encountered an unexpected exception\n");

        ContainerLaunchException error = assertThrows(
                ContainerLaunchException.class,
                () -> strategy(Duration.ofMinutes(5)).waitUntilReady(target)
        );

        assertEquals("Spigot container exited before readiness was reached.", error.getMessage());
    }

    @Test
    void waitUntilReadyFailsWhenRconNeverStarts() {
        FakeTarget target = new FakeTarget(true, "[Server thread/INFO]: Done (2.100s)! For help, type \"help\"\n");

        ContainerLaunchException error = assertThrows(
                ContainerLaunchException.class,
                () -> strategy(Duration.ofMillis(50)).waitUntilReady(target)
        );

        assertEquals("Startup timeout exceeded while waiting for Spigot readiness.", error.getMessage());
    }

    private static RconReadyWaitStrategy strategy(Duration startupTimeout) {
        RconReadyWaitStrategy strategy = new RconReadyWaitStrategy(Duration.ofMillis(5));
        strategy.withStartupTimeout(startupTimeout);
        return strategy;
    }

    private record FakeTarget(boolean running, String logs) implements WaitStrategyTarget {

        @Override
        public boolean isRunning() {
            return running;
        }

        @Override
        public String getLogs() {
            return logs;
        }

        @Override
        public List<Integer> getExposedPorts() {
            return List.of();
        }

        @Override
        public InspectContainerResponse getContainerInfo() {
            return null;
        }
    }
}
