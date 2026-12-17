package org.jconomy.integration.spigot.harness;

import javax.net.SocketFactory;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;

class RconCommandExecutor implements CommandExecutor {

    private static final int AUTH_TYPE = 3;
    private static final int EXECUTE_TYPE = 2;

    private final String host;
    private final int port;
    private final String password;
    private final Duration timeout;
    private final SocketFactory socketFactory;

    RconCommandExecutor(String host, int port, String password, Duration timeout) {
        this(host, port, password, timeout, SocketFactory.getDefault());
    }

    RconCommandExecutor(String host, int port, String password, Duration timeout, SocketFactory socketFactory) {
        this.host = Objects.requireNonNull(host, "host");
        this.port = port;
        this.password = Objects.requireNonNull(password, "password");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.socketFactory = Objects.requireNonNull(socketFactory, "socketFactory");
    }

    @Override
    public CommandResult execute(String command) {
        try (Socket socket = socketFactory.createSocket()) {
            socket.connect(new InetSocketAddress(host, port), (int) timeout.toMillis());
            socket.setSoTimeout((int) timeout.toMillis());

            OutputStream output = socket.getOutputStream();
            DataInputStream input = new DataInputStream(socket.getInputStream());

            writePacket(output, 1, AUTH_TYPE, password);
            Packet authResponse = readPacket(input);
            if (authResponse.requestId == -1) {
                return new CommandResult(false, "RCON authentication failed.");
            }

            writePacket(output, 2, EXECUTE_TYPE, command);
            Packet commandResponse = readPacket(input);

            return new CommandResult(true, commandResponse.payload);
        } catch (IOException exception) {
            return new CommandResult(false, exception.getMessage() == null ? "RCON command failed." : exception.getMessage());
        }
    }

    // Vanilla's RCON server reads each packet with a single read and drops the
    // connection on a partial one, so a packet must leave in one write.
    private void writePacket(OutputStream output, int requestId, int type, String payload) throws IOException {
        byte[] payloadBytes = payload.getBytes(StandardCharsets.UTF_8);
        int length = 4 + 4 + payloadBytes.length + 2;

        byte[] packet = ByteBuffer.allocate(4 + length)
                .order(ByteOrder.LITTLE_ENDIAN)
                .putInt(length)
                .putInt(requestId)
                .putInt(type)
                .put(payloadBytes)
                .put((byte) 0)
                .put((byte) 0)
                .array();
        output.write(packet);
        output.flush();
    }

    private Packet readPacket(DataInputStream input) throws IOException {
        int length = Integer.reverseBytes(input.readInt());
        int requestId = Integer.reverseBytes(input.readInt());
        int type = Integer.reverseBytes(input.readInt());

        byte[] payload = new byte[Math.max(0, length - 10)];
        input.readFully(payload);
        input.readByte();
        input.readByte();

        return new Packet(requestId, type, new String(payload, StandardCharsets.UTF_8));
    }

    private static final class Packet {

        private final int requestId;
        private final int type;
        private final String payload;

        private Packet(int requestId, int type, String payload) {
            this.requestId = requestId;
            this.type = type;
            this.payload = payload;
        }
    }
}
