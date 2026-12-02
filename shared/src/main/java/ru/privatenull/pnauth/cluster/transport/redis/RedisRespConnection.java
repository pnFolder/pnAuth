package ru.privatenull.pnauth.cluster.transport.redis;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

final class RedisRespConnection implements AutoCloseable {
    private static final byte[] CRLF = new byte[]{'\r', '\n'};

    private final Socket socket;
    private final BufferedInputStream input;
    private final BufferedOutputStream output;

    RedisRespConnection(RedisEndpoint endpoint) throws IOException {
        this.socket = createSocket(endpoint);
        try {
            this.input = new BufferedInputStream(socket.getInputStream());
            this.output = new BufferedOutputStream(socket.getOutputStream());
            this.socket.setSoTimeout(15_000);
            if (endpoint.password() != null) {
                RespValue auth = endpoint.username() == null
                        ? command("AUTH", endpoint.password())
                        : command("AUTH", endpoint.username(), endpoint.password());
                auth.throwIfError();
            }
            if (endpoint.database() != 0) {
                command("SELECT", Integer.toString(endpoint.database())).throwIfError();
            }
        } catch (IOException | RuntimeException exception) {
            try {
                this.socket.close();
            } catch (IOException closing) {
                exception.addSuppressed(closing);
            }
            throw exception;
        }
    }

    RespValue command(String... arguments) throws IOException {
        output.write(("*" + arguments.length + "\r\n").getBytes(StandardCharsets.US_ASCII));
        for (String argument : arguments) {
            byte[] bytes = argument.getBytes(StandardCharsets.UTF_8);
            output.write(("$" + bytes.length + "\r\n").getBytes(StandardCharsets.US_ASCII));
            output.write(bytes);
            output.write(CRLF);
        }
        output.flush();
        return readValue();
    }

    private RespValue readValue() throws IOException {
        int prefix = input.read();
        return switch (prefix) {
            case '+' -> new RespValue.Text(readLine());
            case '-' -> new RespValue.Error(readLine());
            case ':' -> new RespValue.Integer(Long.parseLong(readLine()));
            case '$' -> {
                int length = Integer.parseInt(readLine());
                if (length < 0) {
                    yield RespValue.Null.INSTANCE;
                }
                String text = new String(readExact(length), StandardCharsets.UTF_8);
                readCrLf();
                yield new RespValue.Text(text);
            }
            case '*' -> {
                int size = Integer.parseInt(readLine());
                if (size < 0) {
                    yield RespValue.Null.INSTANCE;
                }
                List<RespValue> values = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    values.add(readValue());
                }
                yield new RespValue.Array(values);
            }
            case -1 -> throw new EOFException("Redis closed the connection");
            default -> throw new IllegalStateException("Unknown Redis RESP prefix: " + prefix);
        };
    }

    private String readLine() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        while (true) {
            int value = input.read();
            if (value < 0) {
                throw new EOFException("Redis closed the connection");
            }
            if (value == '\r') {
                if (input.read() != '\n') {
                    throw new IllegalStateException("Invalid Redis line ending");
                }
                return bytes.toString(StandardCharsets.UTF_8);
            }
            bytes.write(value);
        }
    }

    private byte[] readExact(int length) throws IOException {
        byte[] result = new byte[length];
        int offset = 0;
        while (offset < length) {
            int read = input.read(result, offset, length - offset);
            if (read < 0) {
                throw new EOFException("Redis closed the connection");
            }
            offset += read;
        }
        return result;
    }

    private void readCrLf() throws IOException {
        if (input.read() != '\r' || input.read() != '\n') {
            throw new IllegalStateException("Invalid Redis bulk ending");
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    private static Socket createSocket(RedisEndpoint endpoint) throws IOException {
        if (!endpoint.tls()) {
            return new Socket(endpoint.host(), endpoint.port());
        }
        SSLSocket socket = (SSLSocket) SSLSocketFactory.getDefault().createSocket(endpoint.host(), endpoint.port());
        SSLParameters parameters = new SSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        socket.setSSLParameters(parameters);
        socket.startHandshake();
        return socket;
    }
}
