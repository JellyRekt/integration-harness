package org.jconomy.integration.spigot.harness;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.zip.GZIPOutputStream;

class PlayerDataEncoder {

    private static final byte TAG_END = 0;
    private static final byte TAG_STRING = 8;
    private static final byte TAG_COMPOUND = 10;

    byte[] encode(String playerName) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream nbt = new DataOutputStream(new GZIPOutputStream(bytes))) {
            nbt.writeByte(TAG_COMPOUND);
            nbt.writeUTF("");
            nbt.writeByte(TAG_COMPOUND);
            nbt.writeUTF("bukkit");
            nbt.writeByte(TAG_STRING);
            nbt.writeUTF("lastKnownName");
            nbt.writeUTF(playerName);
            nbt.writeByte(TAG_END);
            nbt.writeByte(TAG_END);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to encode player data for " + playerName, exception);
        }
        return bytes.toByteArray();
    }
}
