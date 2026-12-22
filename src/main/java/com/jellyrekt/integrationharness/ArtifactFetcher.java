package com.jellyrekt.integrationharness;

import java.nio.file.Path;

interface ArtifactFetcher {

    void download(String url, Path destination);
}
