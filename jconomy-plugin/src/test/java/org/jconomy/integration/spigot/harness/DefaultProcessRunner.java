package org.jconomy.integration.spigot.harness;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

class DefaultProcessRunner implements ProcessRunner {

    @Override
    public ProcessResult run(List<String> command, Duration timeout) {
        Path stdoutFile = createTempFile("stdout");
        Path stderrFile = createTempFile("stderr");

        try {
            Process process = new ProcessBuilder(command)
                    .redirectOutput(stdoutFile.toFile())
                    .redirectError(stderrFile.toFile())
                    .start();
            boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly().waitFor();
                return new ProcessResult(-1, read(stdoutFile), read(stderrFile), true);
            }

            return new ProcessResult(process.exitValue(), read(stdoutFile), read(stderrFile), false);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to start process: " + String.join(" ", command), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for process: " + String.join(" ", command), exception);
        } finally {
            deleteQuietly(stdoutFile);
            deleteQuietly(stderrFile);
        }
    }

    private static Path createTempFile(String stream) {
        try {
            return Files.createTempFile("process-" + stream + "-", ".log");
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to create a file for process " + stream + ".", exception);
        }
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
        }
    }
}
