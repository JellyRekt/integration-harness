package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DefaultProcessRunnerTests {

    @Test
    void runReturnsOutputLargerThanThePipeBuffer() {
        String java = ProcessHandle.current().info().command().orElseThrow();
        List<String> command = List.of(java, "-cp", System.getProperty("java.class.path"), LoudProcess.class.getName());

        ProcessResult result = new DefaultProcessRunner().run(command, Duration.ofSeconds(20));

        assertFalse(result.timedOut());
        assertEquals(LoudProcess.LINES * (LoudProcess.LINE.length() + 1), result.stdout().length());
    }
}
