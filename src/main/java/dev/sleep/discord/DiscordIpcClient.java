package dev.sleep.discord;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.Kernel32Util;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.ptr.IntByReference;
import dev.sleep.storage.JsonSupport;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

final class DiscordIpcClient implements AutoCloseable {
    private static final int OP_HANDSHAKE = 0;
    private static final int OP_FRAME = 1;
    private static final int HEADER_SIZE = 8;
    private static final int MAX_FRAME_BYTES = 1024 * 1024;

    private final String clientId;
    private final ObjectMapper mapper = JsonSupport.mapper();
    private HANDLE pipe;

    DiscordIpcClient(String clientId) {
        if (clientId == null || !clientId.matches("\\d{15,22}")) {
            throw new IllegalArgumentException("Discord Application ID inválido");
        }
        this.clientId = clientId;
    }

    synchronized void connect() throws IOException {
        if (isConnected()) return;
        for (int index = 0; index < 10; index++) {
            String path = "\\\\.\\pipe\\discord-ipc-" + index;
            HANDLE candidate = Kernel32.INSTANCE.CreateFile(
                    path,
                    WinNT.GENERIC_READ | WinNT.GENERIC_WRITE,
                    0,
                    null,
                    WinNT.OPEN_EXISTING,
                    0,
                    null
            );
            if (candidate != null && !WinBase.INVALID_HANDLE_VALUE.equals(candidate)) {
                pipe = candidate;
                try {
                    handshake();
                    return;
                } catch (IOException e) {
                    close();
                }
            }
        }
        throw new IOException("Discord desktop não está disponível para Rich Presence");
    }

    synchronized boolean isConnected() {
        return pipe != null && !WinBase.INVALID_HANDLE_VALUE.equals(pipe);
    }

    synchronized void setActivity(DiscordActivity activity) throws IOException {
        requireConnected();

        ObjectNode request = mapper.createObjectNode();
        request.put("cmd", "SET_ACTIVITY");
        request.put("nonce", UUID.randomUUID().toString());

        ObjectNode args = request.putObject("args");
        args.put("pid", ProcessHandle.current().pid());
        ObjectNode payload = args.putObject("activity");

        if (activity.details() != null) payload.put("details", activity.details());
        if (activity.state() != null) payload.put("state", activity.state());
        if (activity.startedAt() != null) {
            payload.putObject("timestamps").put("start", activity.startedAt().getEpochSecond());
        }
        if (activity.largeImageKey() != null) {
            ObjectNode assets = payload.putObject("assets");
            assets.put("large_image", activity.largeImageKey());
            if (activity.largeImageText() != null) assets.put("large_text", activity.largeImageText());
        }

        writeFrame(OP_FRAME, mapper.writeValueAsBytes(request));
        readFrame(); // drain Discord's response so the pipe never accumulates ACK frames
    }

    synchronized void clearActivity() throws IOException {
        requireConnected();
        ObjectNode request = mapper.createObjectNode();
        request.put("cmd", "SET_ACTIVITY");
        request.put("nonce", UUID.randomUUID().toString());
        ObjectNode args = request.putObject("args");
        args.put("pid", ProcessHandle.current().pid());
        args.putNull("activity");
        writeFrame(OP_FRAME, mapper.writeValueAsBytes(request));
        readFrame();
    }

    private void handshake() throws IOException {
        ObjectNode hello = mapper.createObjectNode();
        hello.put("v", 1);
        hello.put("client_id", clientId);
        writeFrame(OP_HANDSHAKE, mapper.writeValueAsBytes(hello));
        Frame response = readFrame();
        if (response.opcode() != OP_FRAME) {
            throw new IOException("Discord IPC recusou o handshake");
        }
    }

    private void requireConnected() throws IOException {
        if (!isConnected()) throw new IOException("Discord IPC não conectado");
    }

    private void writeFrame(int opcode, byte[] payload) throws IOException {
        if (payload.length > MAX_FRAME_BYTES) throw new IOException("Discord IPC frame muito grande");
        ByteBuffer frame = ByteBuffer.allocate(HEADER_SIZE + payload.length).order(ByteOrder.LITTLE_ENDIAN);
        frame.putInt(opcode);
        frame.putInt(payload.length);
        frame.put(payload);
        writeAll(frame.array());
    }

    private Frame readFrame() throws IOException {
        byte[] header = readExactly(HEADER_SIZE);
        ByteBuffer buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        int opcode = buffer.getInt();
        int length = buffer.getInt();
        if (length < 0 || length > MAX_FRAME_BYTES) throw new IOException("Discord IPC frame inválido");
        return new Frame(opcode, readExactly(length));
    }

    private void writeAll(byte[] data) throws IOException {
        IntByReference written = new IntByReference();
        if (!Kernel32.INSTANCE.WriteFile(pipe, data, data.length, written, null) || written.getValue() != data.length) {
            throw new IOException("Falha ao escrever no Discord IPC: " + Kernel32.INSTANCE.GetLastError());
        }
    }

    private byte[] readExactly(int size) throws IOException {
        byte[] result = new byte[size];
        int offset = 0;
        while (offset < size) {
            byte[] chunk = new byte[size - offset];
            IntByReference read = new IntByReference();
            if (!Kernel32.INSTANCE.ReadFile(pipe, chunk, chunk.length, read, null)) {
                throw new IOException("Falha ao ler Discord IPC: " + Kernel32.INSTANCE.GetLastError());
            }
            int count = read.getValue();
            if (count <= 0) throw new EOFException("Discord IPC foi encerrado");
            System.arraycopy(chunk, 0, result, offset, count);
            offset += count;
        }
        return result;
    }

    @Override
    public synchronized void close() {
        if (pipe != null && !WinBase.INVALID_HANDLE_VALUE.equals(pipe)) {
            try {
                Kernel32Util.closeHandle(pipe);
            } catch (RuntimeException ignored) {
                // Discord may already have closed the pipe.
            }
        }
        pipe = null;
    }

    private record Frame(int opcode, byte[] payload) { }
}
