package org.jconomy.integration.spigot.harness;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

class RuntimeImageBuildContext {

    private static final String DOCKERFILE_RESOURCE = "docker/runtime/Dockerfile";

    private final Path directory;

    RuntimeImageBuildContext(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    Path prepare() {
        try (InputStream dockerfile = RuntimeImageBuildContext.class.getClassLoader().getResourceAsStream(DOCKERFILE_RESOURCE)) {
            if (dockerfile == null) {
                throw new IllegalStateException("Missing classpath resource: " + DOCKERFILE_RESOURCE);
            }
            Files.createDirectories(directory);
            Files.copy(dockerfile, directory.resolve("Dockerfile"), StandardCopyOption.REPLACE_EXISTING);
            return directory;
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to prepare the runtime image build context in " + directory, exception);
        }
    }
}
