package com.jellyrekt.integrationharness.probe;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipFile;

public final class ProbePlugin extends JavaPlugin {

    public static final String NAME = "HarnessProbe";
    public static final String COMMAND = "probe";
    public static final String REACH_COMMAND = "probe-reach";
    public static final String OPEN_JAR_COMMAND = "probe-open-jar";
    public static final String GREETING_FILE = "greeting.txt";

    private static final int CONNECT_TIMEOUT_MILLIS = 5000;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equals(REACH_COMMAND)) {
            sender.sendMessage(reach(args[0], Integer.parseInt(args[1])));
        } else if (command.getName().equals(OPEN_JAR_COMMAND)) {
            sender.sendMessage(openJar(args[0], args[1]));
        } else {
            sender.sendMessage("probe read: " + readGreeting());
        }
        return true;
    }

    private String readGreeting() {
        try {
            return Files.readString(getDataFolder().toPath().resolve(GREETING_FILE));
        } catch (IOException exception) {
            return "no greeting (" + exception + ")";
        }
    }

    private String openJar(String pathInDataFolder, String entry) {
        try (ZipFile jar = new ZipFile(getDataFolder().toPath().resolve(pathInDataFolder).toFile());
                InputStream content = jar.getInputStream(jar.getEntry(entry))) {
            return "probe read " + entry + " in " + pathInDataFolder + ": " + new String(content.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            return "probe could not open " + pathInDataFolder + " (" + exception + ")";
        }
    }

    private static String reach(String host, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MILLIS);
            return "probe reached " + host + ":" + port;
        } catch (IOException exception) {
            return "probe could not reach " + host + ":" + port + " (" + exception + ")";
        }
    }
}
