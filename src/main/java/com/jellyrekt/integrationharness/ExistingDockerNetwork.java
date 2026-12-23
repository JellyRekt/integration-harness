package com.jellyrekt.integrationharness;

import org.testcontainers.containers.Network;

import java.util.Objects;

// Testcontainers applies network aliases only to a container given a Network, not a network name,
// and the test owns the network, so closing it here must not remove it.
record ExistingDockerNetwork(String id) implements Network {

    ExistingDockerNetwork {
        Objects.requireNonNull(id, "id");
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public void close() {
    }
}
