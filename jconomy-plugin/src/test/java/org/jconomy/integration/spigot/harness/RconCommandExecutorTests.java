package org.jconomy.integration.spigot.harness;

import org.junit.jupiter.api.Test;

import javax.net.SocketFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RconCommandExecutorTests {

    @Test
    void executeReturnsFailureWhenConnectionCannotBeEstablished() {
        RconCommandExecutor executor = new RconCommandExecutor("127.0.0.1", 1, "test-password", Duration.ofMillis(100));

        CommandResult result = executor.execute("version");

        assertFalse(result.delivered());
    }

    @Test
    void executeIncludesFailureOutputWhenConnectionFails() {
        RconCommandExecutor executor = new RconCommandExecutor("127.0.0.1", 1, "test-password", Duration.ofMillis(100));

        CommandResult result = executor.execute("plugins");

        assertTrue(result.output() != null && !result.output().isBlank());
    }

    @Test
    void executeSendsEachPacketInOneWrite() {
        RecordingSocket socket = new RecordingSocket(packet(1, 2, ""), packet(2, 0, "pong"));
        RconCommandExecutor executor = new RconCommandExecutor("127.0.0.1", 25575, "test-password", Duration.ofMillis(100), new FixedSocketFactory(socket));

        CommandResult result = executor.execute("ping");

        assertEquals(new CommandResult(true, "pong"), result);
        assertEquals(2, socket.writes.size());
        assertArrayEquals(packet(1, 3, "test-password"), socket.writes.get(0));
        assertArrayEquals(packet(2, 2, "ping"), socket.writes.get(1));
    }

    private static byte[] packet(int requestId, int type, String payload) {
        byte[] payloadBytes = payload.getBytes(StandardCharsets.UTF_8);
        return ByteBuffer.allocate(14 + payloadBytes.length)
                .order(ByteOrder.LITTLE_ENDIAN)
                .putInt(10 + payloadBytes.length)
                .putInt(requestId)
                .putInt(type)
                .put(payloadBytes)
                .put((byte) 0)
                .put((byte) 0)
                .array();
    }

    private static final class RecordingSocket extends Socket {

        private final List<byte[]> writes = new ArrayList<>();
        private final InputStream responses;

        private RecordingSocket(byte[]... responsePackets) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            for (byte[] responsePacket : responsePackets) {
                bytes.writeBytes(responsePacket);
            }
            this.responses = new ByteArrayInputStream(bytes.toByteArray());
        }

        @Override
        public void connect(SocketAddress endpoint, int timeout) {
        }

        @Override
        public InputStream getInputStream() {
            return responses;
        }

        @Override
        public OutputStream getOutputStream() {
            return new OutputStream() {
                @Override
                public void write(int value) {
                    writes.add(new byte[]{(byte) value});
                }

                @Override
                public void write(byte[] buffer, int offset, int length) {
                    writes.add(Arrays.copyOfRange(buffer, offset, offset + length));
                }
            };
        }
    }

    private static final class FixedSocketFactory extends SocketFactory {

        private final Socket socket;

        private FixedSocketFactory(Socket socket) {
            this.socket = socket;
        }

        @Override
        public Socket createSocket() {
            return socket;
        }

        @Override
        public Socket createSocket(String host, int port) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Socket createSocket(InetAddress host, int port) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) {
            throw new UnsupportedOperationException();
        }
    }
}
