package com.jellyrekt.integrationharness;

interface DockerClient {

    boolean imageExists(String imageName);

    void buildImage(String imageName);
}
