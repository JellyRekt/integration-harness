package org.jconomy.integration.spigot.harness;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import org.jconomy.JConomyExtension;

final class ExtensionJar {

    private ExtensionJar() {
    }

    static Path build(Path jar, Class<? extends JConomyExtension> extensionClass) {
        var classResource = extensionClass.getName().replace('.', '/') + ".class";
        try {
            Files.createDirectories(jar.getParent());
            try (var output = new JarOutputStream(Files.newOutputStream(jar));
                    InputStream classBytes = extensionClass.getClassLoader().getResourceAsStream(classResource)) {
                if (classBytes == null) {
                    throw new IllegalStateException("Missing class resource: " + classResource);
                }
                output.putNextEntry(new JarEntry(classResource));
                classBytes.transferTo(output);
                output.closeEntry();

                output.putNextEntry(new JarEntry("META-INF/services/" + JConomyExtension.class.getName()));
                output.write((extensionClass.getName() + "\n").getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
            }
            return jar;
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to build extension jar " + jar, exception);
        }
    }
}
