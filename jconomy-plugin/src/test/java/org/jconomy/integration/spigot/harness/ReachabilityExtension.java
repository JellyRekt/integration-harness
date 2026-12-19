package org.jconomy.integration.spigot.harness;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

import org.jconomy.JConomyExtension;
import org.jconomy.config.JConomyConfig;
import org.jconomy.dependencyinjection.JConomyServiceProvider;

public class ReachabilityExtension extends JConomyExtension {

    static final String HOST_KEY = "test-extension.target.host";
    static final String PORT_KEY = "test-extension.target.port";
    static final String RESULT_KEY = "test-extension.result";
    static final String REACHED = "reached";

    private static final int CONNECT_TIMEOUT_MILLIS = 5000;

    @Override
    public String getName() {
        return "reachability";
    }

    @Override
    public void onServicesReady(JConomyServiceProvider provider) {
        var config = provider.getRequiredService(JConomyConfig.class);
        config.set(RESULT_KEY, connect(config.getString(HOST_KEY), config.getInt(PORT_KEY)));
        config.save();
    }

    private static String connect(String host, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MILLIS);
            return REACHED;
        } catch (IOException exception) {
            return exception.toString();
        }
    }
}
