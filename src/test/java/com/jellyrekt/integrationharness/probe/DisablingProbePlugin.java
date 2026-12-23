package com.jellyrekt.integrationharness.probe;

import org.bukkit.plugin.java.JavaPlugin;

public final class DisablingProbePlugin extends JavaPlugin {

    public static final String NAME = "HarnessDisablingProbe";
    public static final String REASON = "disabling itself because the test asked it to";

    @Override
    public void onEnable() {
        getLogger().severe(REASON);
        getServer().getPluginManager().disablePlugin(this);
    }
}
