package org.jconomy.extension.testing;

import java.nio.file.Path;

interface SpigotJarBuilder {

    Path buildSpigotJar(Path buildToolsJar, String spigotVersion, Path workspace);
}
