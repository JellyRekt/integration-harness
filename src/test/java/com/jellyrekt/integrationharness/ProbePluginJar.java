package com.jellyrekt.integrationharness;

import com.jellyrekt.integrationharness.probe.ProbePlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

final class ProbePluginJar {

    private static final String PLUGIN_YML = String.join("\n",
            "name: " + ProbePlugin.NAME,
            "version: '1.0'",
            "main: " + ProbePlugin.class.getName(),
            "api-version: '1.16'",
            "commands:",
            "  " + ProbePlugin.COMMAND + ": {}",
            "");

    private ProbePluginJar() {
    }

    static Path build(Path jar) {
        String classResource = ProbePlugin.class.getName().replace('.', '/') + ".class";
        try {
            Files.createDirectories(jar.getParent());
            try (var output = new JarOutputStream(Files.newOutputStream(jar));
                    InputStream classBytes = ProbePlugin.class.getClassLoader().getResourceAsStream(classResource)) {
                if (classBytes == null) {
                    throw new IllegalStateException("Missing class resource: " + classResource);
                }
                output.putNextEntry(new JarEntry(classResource));
                classBytes.transferTo(output);
                output.closeEntry();

                output.putNextEntry(new JarEntry("plugin.yml"));
                output.write(PLUGIN_YML.getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
            }
            return jar;
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to build plugin jar " + jar, exception);
        }
    }
}
