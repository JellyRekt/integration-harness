package com.jellyrekt.integrationharness;

import com.jellyrekt.integrationharness.probe.DisablingProbePlugin;
import com.jellyrekt.integrationharness.probe.ProbePlugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

final class ProbePluginJar {

    private ProbePluginJar() {
    }

    static Path build(Path directory) {
        return build(directory, ProbePlugin.NAME, ProbePlugin.class, "commands:\n  "
                + String.join(": {}\n  ", ProbePlugin.COMMAND, ProbePlugin.REACH_COMMAND, ProbePlugin.OPEN_JAR_COMMAND) + ": {}\n");
    }

    static Path buildDisabling(Path directory) {
        return build(directory, DisablingProbePlugin.NAME, DisablingProbePlugin.class, "");
    }

    private static Path build(Path directory, String name, Class<? extends JavaPlugin> main, String commands) {
        Path jar = directory.resolve(name + ".jar");
        String pluginYml = String.join("\n",
                "name: " + name,
                "version: '1.0'",
                "main: " + main.getName(),
                "api-version: '1.16'",
                commands);
        String classResource = main.getName().replace('.', '/') + ".class";
        try {
            Files.createDirectories(directory);
            try (var output = new JarOutputStream(Files.newOutputStream(jar));
                    InputStream classBytes = main.getClassLoader().getResourceAsStream(classResource)) {
                if (classBytes == null) {
                    throw new IllegalStateException("Missing class resource: " + classResource);
                }
                output.putNextEntry(new JarEntry(classResource));
                classBytes.transferTo(output);
                output.closeEntry();

                output.putNextEntry(new JarEntry("plugin.yml"));
                output.write(pluginYml.getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
            }
            return jar;
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to build plugin jar " + jar, exception);
        }
    }
}
