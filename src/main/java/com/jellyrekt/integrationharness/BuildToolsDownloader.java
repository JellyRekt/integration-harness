package com.jellyrekt.integrationharness;

import java.nio.file.Path;

interface BuildToolsDownloader {

    void download(Path destination);
}
