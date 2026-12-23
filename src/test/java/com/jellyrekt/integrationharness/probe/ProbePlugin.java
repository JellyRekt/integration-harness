package com.jellyrekt.integrationharness.probe;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;

public final class ProbePlugin extends JavaPlugin {

    public static final String NAME = "HarnessProbe";
    public static final String COMMAND = "probe";
    public static final String GREETING_FILE = "greeting.txt";

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("probe read: " + readGreeting());
        return true;
    }

    private String readGreeting() {
        try {
            return Files.readString(getDataFolder().toPath().resolve(GREETING_FILE));
        } catch (IOException exception) {
            return "no greeting (" + exception + ")";
        }
    }
}
