package org.jconomy.integration.spigot.harness;

import org.jconomy.JConomyExtension;
import org.jconomy.config.JConomyConfig;
import org.jconomy.dependencyinjection.JConomyServiceProvider;

public class ConfigEchoExtension extends JConomyExtension {

    static final String SEEDED_KEY = "test-extension.seeded";
    static final String SEEN_KEY = "test-extension.seen";

    @Override
    public String getName() {
        return "config-echo";
    }

    @Override
    public void onServicesReady(JConomyServiceProvider provider) {
        var config = provider.getRequiredService(JConomyConfig.class);
        config.set(SEEN_KEY, config.getString(SEEDED_KEY));
        config.save();
    }
}
