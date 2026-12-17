package org.jconomy.extension.testing;

interface DockerClient {

    boolean imageExists(String imageName);

    void buildImage(String imageName);
}
