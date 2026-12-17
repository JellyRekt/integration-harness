package org.jconomy.extension.testing;

import java.nio.file.Path;

interface ArtifactFetcher {

    void download(String url, Path destination);
}
