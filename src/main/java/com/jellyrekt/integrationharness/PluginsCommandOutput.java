package com.jellyrekt.integrationharness;

import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class PluginsCommandOutput {

    // Bukkit's plugins command writes the only enabled state it reports as a colour:
    // green for an enabled plugin, red for a disabled one.
    private static final Pattern ENABLED_PLUGIN = Pattern.compile("§a([^§,\\s]+)");

    private final Set<String> enabledPlugins;

    PluginsCommandOutput(String output) {
        this.enabledPlugins = ENABLED_PLUGIN.matcher(Objects.requireNonNull(output, "output"))
                .results()
                .map(match -> match.group(1))
                .collect(Collectors.toUnmodifiableSet());
    }

    boolean isEnabled(String pluginName) {
        return enabledPlugins.contains(pluginName);
    }
}
