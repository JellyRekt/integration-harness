package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerDataEncoderTests {

    private static final byte TAG_END = 0;
    private static final byte TAG_STRING = 8;
    private static final byte TAG_COMPOUND = 10;

    @Test
    void encodeWritesTheLastKnownNameBukkitReadsAsThePlayersName() throws IOException {
        byte[] playerData = new PlayerDataEncoder().encode("Alice");

        try (DataInputStream nbt = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(playerData)))) {
            assertEquals(TAG_COMPOUND, nbt.readByte());
            assertEquals("", nbt.readUTF());
            assertEquals(TAG_COMPOUND, nbt.readByte());
            assertEquals("bukkit", nbt.readUTF());
            assertEquals(TAG_STRING, nbt.readByte());
            assertEquals("lastKnownName", nbt.readUTF());
            assertEquals("Alice", nbt.readUTF());
            assertEquals(TAG_END, nbt.readByte());
            assertEquals(TAG_END, nbt.readByte());
            assertEquals(-1, nbt.read());
        }
    }
}
