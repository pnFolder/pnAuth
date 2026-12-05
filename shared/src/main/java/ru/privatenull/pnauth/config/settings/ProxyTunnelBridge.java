package ru.privatenull.pnauth.config.settings;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Локальный HTTP/CONNECT-мост на {@code 127.0.0.1} для прокси, которые {@link java.net.http.HttpClient}
 * не умеет открывать напрямую: {@code SOCKS5}, {@code SOCKS4/4a}, {@code HTTPS}, а также HTTP-прокси
 * с кастомными заголовками из {@code proxy-headers}.
 *
 * <p>Трафик остаётся внутри loopback-интерфейса машины сервера; при перезагрузке настроек
 * неиспользуемые мосты и их активные сокеты закрываются сразу.
 */
final class ProxyTunnelBridge {
    private static final int MAX_HEADER_BYTES = 64 * 1024;
    private static final int PIPE_BUFFER_BYTES = 16 * 1024;

    private record RelayKey(HttpSettings.Proxy proxy, Map<String, String> proxyHeaders, Duration connectTimeout) {
    }

    private static final ConcurrentHashMap<RelayKey, Relay> RELAYS = new ConcurrentHashMap<>();

    private ProxyTunnelBridge() {
    }

    static InetSocketAddress acquire(HttpSettings.Proxy proxy, Map<String, String> proxyHeaders, Duration connectTimeout) {
        Map<String, String> headers = effectiveHeaders(proxy, proxyHeaders);
        RelayKey key = new RelayKey(proxy, headers, connectTimeout);
        Relay relay = RELAYS.compute(key, (ignored, existing) -> {
            if (existing != null && !existing.isClosed()) {
                return existing;
            }
            return Relay.start(proxy, headers, connectTimeout);
        });
        return relay.localAddress();
    }

    /** Закрывает локальные мосты, которые больше не нужны после смены {@code config.yml → network.proxy}. */
    static void retainFor(HttpSettings active) {
        Set<RelayKey> keep = new HashSet<>();
        if (active != null) {
            Duration timeout = active.connectTimeout();
            Map<String, String> headers = active.proxyHeaders();
            active.proxy().filter(proxy -> needsBridge(proxy, headers))
                .ifPresent(proxy -> keep.add(new RelayKey(proxy, effectiveHeaders(proxy, headers), timeout)));
            active.serviceProxies().values().stream()
                .flatMap(Optional::stream)
                .filter(proxy -> needsBridge(proxy, headers))
                .forEach(proxy -> keep.add(new RelayKey(proxy, effectiveHeaders(proxy, headers), timeout)));
        }
        Iterator<Map.Entry<RelayKey, Relay>> iterator = RELAYS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<RelayKey, Relay> entry = iterator.next();
            if (!keep.contains(entry.getKey())) {
                iterator.remove();
                entry.getValue().close();
            }
        }
    }

    static void closeAll() {
        Iterator<Map.Entry<RelayKey, Relay>> iterator = RELAYS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<RelayKey, Relay> entry = iterator.next();
            iterator.remove();
            entry.getValue().close();
        }
    }

    static boolean needsBridge(HttpSettings.Proxy proxy, Map<String, String> proxyHeaders) {
        if (proxy == null) {
            return false;
        }
        return proxy.type() != HttpSettings.ProxyType.HTTP
            || (proxyHeaders != null && !proxyHeaders.isEmpty());
    }

    private static Map<String, String> effectiveHeaders(HttpSettings.Proxy proxy, Map<String, String> proxyHeaders) {
        if (proxy == null || proxy.type() == HttpSettings.ProxyType.SOCKS4 || proxy.type() == HttpSettings.ProxyType.SOCKS5) {
            return Map.of();
        }
        return proxyHeaders == null || proxyHeaders.isEmpty() ? Map.of() : Map.copyOf(proxyHeaders);
    }

    private static final class Relay implements AutoCloseable {
        private final HttpSettings.Proxy upstream;
        private final Map<String, String> proxyHeaders;
        private final Duration connectTimeout;
        private final ServerSocket server;
        private final InetSocketAddress localAddress;
        private final AtomicBoolean closed = new AtomicBoolean();
        private final Set<Socket> activeSockets = ConcurrentHashMap.newKeySet();

        private Relay(HttpSettings.Proxy upstream, Map<String, String> proxyHeaders, Duration connectTimeout, ServerSocket server) {
            this.upstream = upstream;
            this.proxyHeaders = proxyHeaders;
            this.connectTimeout = connectTimeout;
            this.server = server;
            this.localAddress = new InetSocketAddress(InetAddress.getLoopbackAddress(), server.getLocalPort());
        }

        static Relay start(HttpSettings.Proxy upstream, Map<String, String> proxyHeaders, Duration connectTimeout) {
            try {
                ServerSocket server = new ServerSocket(0, 64, InetAddress.getLoopbackAddress());
                Relay relay = new Relay(upstream, proxyHeaders, connectTimeout, server);
                Thread acceptThread = new Thread(relay::acceptLoop, "pnauth-proxy-" + upstream.type().scheme() + "-" + server.getLocalPort());
                acceptThread.setDaemon(true);
                acceptThread.start();
                return relay;
            } catch (IOException error) {
                throw new IllegalStateException("Не удалось открыть локальный мост для прокси " + upstream, error);
            }
        }

        InetSocketAddress localAddress() {
            return localAddress;
        }

        boolean isClosed() {
            return closed.get() || server.isClosed();
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                try {
                    server.close();
                } catch (IOException ignored) {
                }
                for (Socket socket : activeSockets) {
                    closeQuietly(socket);
                }
                activeSockets.clear();
            }
        }

        private void acceptLoop() {
            while (!isClosed()) {
                try {
                    Socket client = server.accept();
                    Thread worker = new Thread(() -> handleClient(client), "pnauth-proxy-conn");
                    worker.setDaemon(true);
                    worker.start();
                } catch (IOException ignored) {
                    if (isClosed()) {
                        return;
                    }
                }
            }
        }

        private void handleClient(Socket client) {
            activeSockets.add(client);
            Socket target = null;
            try {
                client.setTcpNoDelay(true);
                client.setSoTimeout((int) Math.min(Integer.MAX_VALUE, Math.max(10_000L, connectTimeout.toMillis())));
                InputStream clientIn = client.getInputStream();
                OutputStream clientOut = client.getOutputStream();

                String headerBlock = readHeaderBlock(clientIn);
                if (headerBlock == null) {
                    closeTracked(client);
                    return;
                }
                client.setSoTimeout(0);
                int lineEnd = headerBlock.indexOf("\r\n");
                String requestLine = lineEnd >= 0 ? headerBlock.substring(0, lineEnd) : headerBlock;
                String[] parts = requestLine.split(" ");
                if (parts.length < 3) {
                    sendError(clientOut, 400, "Bad Request");
                    closeTracked(client);
                    return;
                }
                String method = parts[0].toUpperCase(Locale.ROOT);
                String rawTarget = parts[1];
                String headers = lineEnd >= 0 ? headerBlock.substring(lineEnd + 2) : "";

                if (upstream.type() == HttpSettings.ProxyType.HTTPS || upstream.type() == HttpSettings.ProxyType.HTTP) {
                    target = upstream.type() == HttpSettings.ProxyType.HTTPS
                        ? openHttpsUpstream()
                        : openPlainUpstream();
                    activeSockets.add(target);
                    String forward = buildUpstreamHttpHeader(method, requestLine, headers, upstream, proxyHeaders);
                    OutputStream upOut = target.getOutputStream();
                    upOut.write(forward.getBytes(StandardCharsets.ISO_8859_1));
                    upOut.flush();
                    bridgeSockets(client, target);
                    return;
                }

                if ("CONNECT".equals(method)) {
                    HostPort hp = parseConnectTarget(rawTarget);
                    target = openSocksTunnel(hp.host(), hp.port());
                    activeSockets.add(target);
                    clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1));
                    clientOut.flush();
                    bridgeSockets(client, target);
                    return;
                }

                TargetRequest resolved = parseHttpRequest(rawTarget, headers);
                target = openSocksTunnel(resolved.host(), resolved.port());
                activeSockets.add(target);
                String originHeader = rewriteForDirectHttp(method, resolved.originPath(), parts[2], headers);
                OutputStream upOut = target.getOutputStream();
                upOut.write(originHeader.getBytes(StandardCharsets.ISO_8859_1));
                upOut.flush();
                bridgeSockets(client, target);
            } catch (Exception failure) {
                try {
                    OutputStream out = client.getOutputStream();
                    sendError(out, 502, "Bad Gateway");
                } catch (IOException ignored) {
                }
            } finally {
                closeTracked(target);
                closeTracked(client);
            }
        }

        private Socket openPlainUpstream() throws IOException {
            int timeoutMs = (int) Math.min(Integer.MAX_VALUE, Math.max(1000L, connectTimeout.toMillis()));
            Socket plain = new Socket();
            try {
                plain.connect(new InetSocketAddress(upstream.host(), upstream.port()), timeoutMs);
                plain.setTcpNoDelay(true);
                return plain;
            } catch (IOException | RuntimeException failure) {
                closeQuietly(plain);
                throw failure;
            }
        }

        private void closeTracked(Socket socket) {
            if (socket != null) {
                activeSockets.remove(socket);
                closeQuietly(socket);
            }
        }

        private Socket openHttpsUpstream() throws IOException {
            int timeoutMs = (int) Math.min(Integer.MAX_VALUE, Math.max(1000L, connectTimeout.toMillis()));
            Socket plain = new Socket();
            plain.connect(new InetSocketAddress(upstream.host(), upstream.port()), timeoutMs);
            plain.setSoTimeout(timeoutMs);
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket ssl = (SSLSocket) factory.createSocket(plain, upstream.host(), upstream.port(), true);
            ssl.startHandshake();
            ssl.setSoTimeout(0);
            ssl.setTcpNoDelay(true);
            return ssl;
        }

        private Socket openSocksTunnel(String targetHost, int targetPort) throws IOException {
            String host = targetHost.startsWith("[") && targetHost.endsWith("]")
                ? targetHost.substring(1, targetHost.length() - 1)
                : targetHost;
            int timeoutMs = (int) Math.min(Integer.MAX_VALUE, Math.max(1000L, connectTimeout.toMillis()));
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress(upstream.host(), upstream.port()), timeoutMs);
                socket.setSoTimeout(timeoutMs);
                socket.setTcpNoDelay(true);
                if (upstream.type() == HttpSettings.ProxyType.SOCKS5) {
                    handshakeSocks5(socket, host, targetPort);
                } else {
                    handshakeSocks4(socket, host, targetPort);
                }
                socket.setSoTimeout(0);
                return socket;
            } catch (IOException | RuntimeException failure) {
                closeQuietly(socket);
                throw failure;
            }
        }

        private void handshakeSocks5(Socket socket, String targetHost, int targetPort) throws IOException {
            OutputStream out = socket.getOutputStream();
            DataInputStream in = new DataInputStream(socket.getInputStream());

            if (upstream.hasLogin()) {
                out.write(new byte[]{0x05, 0x02, 0x00, 0x02});
            } else {
                out.write(new byte[]{0x05, 0x01, 0x00});
            }
            out.flush();

            int version = in.readUnsignedByte();
            int method = in.readUnsignedByte();
            if (version != 0x05) {
                throw new IOException("Некорректный ответ SOCKS5-прокси (версия " + version + ")");
            }
            if (method == 0x02) {
                if (!upstream.hasLogin()) {
                    throw new IOException("SOCKS5-прокси требует логин и пароль");
                }
                byte[] user = upstream.username().getBytes(StandardCharsets.UTF_8);
                byte[] pass = upstream.password().getBytes(StandardCharsets.UTF_8);
                if (user.length > 255 || pass.length > 255) {
                    throw new IOException("Логин или пароль SOCKS5 длиннее 255 байт");
                }
                ByteArrayOutputStream authPacket = new ByteArrayOutputStream(3 + user.length + pass.length);
                authPacket.write(0x01);
                authPacket.write(user.length);
                authPacket.write(user);
                authPacket.write(pass.length);
                authPacket.write(pass);
                out.write(authPacket.toByteArray());
                out.flush();

                in.readUnsignedByte(); // auth version
                int authStatus = in.readUnsignedByte();
                if (authStatus != 0x00) {
                    throw new IOException("SOCKS5-прокси отклонил логин или пароль (код " + authStatus + ")");
                }
            } else if (method != 0x00) {
                throw new IOException("SOCKS5-прокси отклонил доступные методы авторизации (метод " + method + ")");
            }

            ByteArrayOutputStream req = new ByteArrayOutputStream(64);
            req.write(0x05);
            req.write(0x01); // CONNECT
            req.write(0x00); // RSV
            byte[] ipv4 = tryParseIpv4(targetHost);
            byte[] ipv6 = ipv4 == null ? tryParseIpv6(targetHost) : null;
            if (ipv4 != null) {
                req.write(0x01);
                req.write(ipv4);
            } else if (ipv6 != null) {
                req.write(0x04);
                req.write(ipv6);
            } else {
                byte[] hostBytes = targetHost.getBytes(StandardCharsets.UTF_8);
                if (hostBytes.length > 255) {
                    throw new IOException("Слишком длинный хост назначения: " + targetHost);
                }
                req.write(0x03); // DOMAINNAME — резолв на стороне прокси
                req.write(hostBytes.length);
                req.write(hostBytes);
            }
            req.write((targetPort >>> 8) & 0xFF);
            req.write(targetPort & 0xFF);
            out.write(req.toByteArray());
            out.flush();

            int replyVer = in.readUnsignedByte();
            int replyCode = in.readUnsignedByte();
            in.readUnsignedByte(); // RSV
            int atyp = in.readUnsignedByte();
            if (replyVer != 0x05) {
                throw new IOException("Некорректный ответ SOCKS5 при подключении к цели");
            }
            if (replyCode != 0x00) {
                throw new IOException("SOCKS5-прокси не смог подключиться к " + targetHost + ":" + targetPort
                    + " (" + describeSocks5Error(replyCode) + ")");
            }
            switch (atyp) {
                case 0x01 -> in.readFully(new byte[6]);
                case 0x03 -> {
                    int len = in.readUnsignedByte();
                    in.readFully(new byte[len + 2]);
                }
                case 0x04 -> in.readFully(new byte[18]);
                default -> throw new IOException("Неизвестный тип адреса ATYP в ответе SOCKS5: " + atyp);
            }
        }

        private void handshakeSocks4(Socket socket, String targetHost, int targetPort) throws IOException {
            OutputStream out = socket.getOutputStream();
            DataInputStream in = new DataInputStream(socket.getInputStream());

            byte[] userId = upstream.username().getBytes(StandardCharsets.UTF_8);
            byte[] ipv4 = tryParseIpv4(targetHost);
            ByteArrayOutputStream req = new ByteArrayOutputStream(32);
            req.write(0x04);
            req.write(0x01); // CONNECT
            req.write((targetPort >>> 8) & 0xFF);
            req.write(targetPort & 0xFF);
            if (ipv4 != null) {
                req.write(ipv4);
                req.write(userId);
                req.write(0x00);
            } else {
                // SOCKS4a: 0.0.0.1 + имя домена после userId
                req.write(new byte[]{0x00, 0x00, 0x00, 0x01});
                req.write(userId);
                req.write(0x00);
                req.write(targetHost.getBytes(StandardCharsets.UTF_8));
                req.write(0x00);
            }
            out.write(req.toByteArray());
            out.flush();

            byte[] reply = new byte[8];
            in.readFully(reply);
            int code = reply[1] & 0xFF;
            if (code != 0x5A) {
                throw new IOException("SOCKS4-прокси отклонил подключение к " + targetHost + ":" + targetPort
                    + " (" + describeSocks4Error(code) + ")");
            }
        }

        private static void bridgeSockets(Socket client, Socket target) throws InterruptedException {
            CountDownLatch finished = new CountDownLatch(2);
            Thread upstreamWriter = new Thread(() -> {
                pipe(client, target);
                finished.countDown();
            }, "pnauth-proxy-up");
            Thread downstreamWriter = new Thread(() -> {
                pipe(target, client);
                finished.countDown();
            }, "pnauth-proxy-down");
            upstreamWriter.setDaemon(true);
            downstreamWriter.setDaemon(true);
            upstreamWriter.start();
            downstreamWriter.start();
            finished.await();
            closeQuietly(target);
            closeQuietly(client);
        }

        private static void pipe(Socket source, Socket destination) {
            byte[] buffer = new byte[PIPE_BUFFER_BYTES];
            try {
                InputStream in = source.getInputStream();
                OutputStream out = destination.getOutputStream();
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                    out.flush();
                }
                if (!(destination instanceof SSLSocket)) {
                    try {
                        destination.shutdownOutput();
                    } catch (IOException | UnsupportedOperationException ignored) {
                    }
                }
            } catch (IOException ignored) {
                closeQuietly(source);
                closeQuietly(destination);
            }
        }

        private static String readHeaderBlock(InputStream in) throws IOException {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream(512);
            int state = 0;
            while (buffer.size() < MAX_HEADER_BYTES) {
                int b = in.read();
                if (b == -1) {
                    return buffer.size() == 0 ? null : throwEof();
                }
                buffer.write(b);
                if ((state == 0 && b == '\r')
                    || (state == 1 && b == '\n')
                    || (state == 2 && b == '\r')) {
                    state++;
                } else if (state == 3 && b == '\n') {
                    return buffer.toString(StandardCharsets.ISO_8859_1);
                } else {
                    state = (b == '\r') ? 1 : 0;
                }
            }
            throw new IOException("Слишком большой заголовок HTTP-запроса");
        }

        private static String throwEof() throws IOException {
            throw new EOFException("Преждевременный конец HTTP-заголовка");
        }

        private static String buildUpstreamHttpHeader(
            String method,
            String requestLine,
            String rawHeaders,
            HttpSettings.Proxy proxy,
            Map<String, String> extraHeaders
        ) {
            Set<String> customNames = new HashSet<>();
            boolean hasCustomProxyAuth = false;
            if (extraHeaders != null) {
                for (String key : extraHeaders.keySet()) {
                    String lower = key.toLowerCase(Locale.ROOT);
                    customNames.add(lower);
                    if ("proxy-authorization".equals(lower)) {
                        hasCustomProxyAuth = true;
                    }
                }
            }
            boolean connect = "CONNECT".equals(method);
            StringBuilder sb = new StringBuilder(requestLine).append("\r\n");
            for (String line : rawHeaders.split("\r\n")) {
                if (line.isEmpty()) {
                    continue;
                }
                int colon = line.indexOf(':');
                String name = colon > 0 ? line.substring(0, colon).trim().toLowerCase(Locale.ROOT) : "";
                if ("proxy-authorization".equals(name) || customNames.contains(name)) {
                    continue;
                }
                if (!connect && ("connection".equals(name) || "proxy-connection".equals(name))) {
                    continue;
                }
                sb.append(line).append("\r\n");
            }
            if (!connect) {
                sb.append("Connection: close\r\n");
            }
            if (extraHeaders != null) {
                extraHeaders.forEach((key, value) -> sb.append(key).append(": ").append(value).append("\r\n"));
            }
            if (!hasCustomProxyAuth && proxy.hasLogin()) {
                String token = Base64.getEncoder().encodeToString(
                    (proxy.username() + ":" + proxy.password()).getBytes(StandardCharsets.UTF_8)
                );
                sb.append("Proxy-Authorization: Basic ").append(token).append("\r\n");
            }
            sb.append("\r\n");
            return sb.toString();
        }

        private static String rewriteForDirectHttp(String method, String originPath, String version, String rawHeaders) {
            StringBuilder sb = new StringBuilder();
            sb.append(method).append(' ').append(originPath).append(' ').append(version).append("\r\n");
            for (String line : rawHeaders.split("\r\n")) {
                if (line.isEmpty()) {
                    continue;
                }
                if (line.regionMatches(true, 0, "Proxy-Connection:", 0, "Proxy-Connection:".length())
                    || line.regionMatches(true, 0, "Proxy-Authorization:", 0, "Proxy-Authorization:".length())
                    || line.regionMatches(true, 0, "Connection:", 0, "Connection:".length())) {
                    continue;
                }
                sb.append(line).append("\r\n");
            }
            sb.append("Connection: close\r\n\r\n");
            return sb.toString();
        }

        private record HostPort(String host, int port) {
        }

        private record TargetRequest(String host, int port, String originPath) {
        }

        private static HostPort parseConnectTarget(String rawTarget) throws IOException {
            if (rawTarget.startsWith("[")) {
                int close = rawTarget.indexOf(']');
                if (close <= 1 || close + 2 >= rawTarget.length() || rawTarget.charAt(close + 1) != ':') {
                    throw new IOException("Некорректный CONNECT-адрес: " + rawTarget);
                }
                return new HostPort(rawTarget.substring(1, close), Integer.parseInt(rawTarget.substring(close + 2)));
            }
            int colon = rawTarget.lastIndexOf(':');
            if (colon <= 0) {
                throw new IOException("Некорректный CONNECT-адрес: " + rawTarget);
            }
            return new HostPort(rawTarget.substring(0, colon), Integer.parseInt(rawTarget.substring(colon + 1)));
        }

        private static TargetRequest parseHttpRequest(String rawTarget, String headers) throws IOException {
            if (rawTarget.startsWith("http://") || rawTarget.startsWith("https://")) {
                URI uri = URI.create(rawTarget);
                String host = uri.getHost();
                if (host == null) {
                    throw new IOException("Отсутствует хост в URL: " + rawTarget);
                }
                int port = uri.getPort() > 0 ? uri.getPort() : ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80);
                String path = uri.getRawPath();
                if (path == null || path.isEmpty()) {
                    path = "/";
                }
                if (uri.getRawQuery() != null) {
                    path += "?" + uri.getRawQuery();
                }
                return new TargetRequest(host, port, path);
            }
            for (String line : headers.split("\r\n")) {
                if (line.regionMatches(true, 0, "Host:", 0, "Host:".length())) {
                    String hostHeader = line.substring(5).trim();
                    if (hostHeader.startsWith("[")) {
                        int close = hostHeader.indexOf(']');
                        String host = hostHeader.substring(1, close);
                        int port = (close + 1 < hostHeader.length() && hostHeader.charAt(close + 1) == ':')
                            ? Integer.parseInt(hostHeader.substring(close + 2))
                            : 80;
                        return new TargetRequest(host, port, rawTarget);
                    }
                    int colon = hostHeader.lastIndexOf(':');
                    if (colon > 0) {
                        return new TargetRequest(hostHeader.substring(0, colon), Integer.parseInt(hostHeader.substring(colon + 1)), rawTarget);
                    }
                    return new TargetRequest(hostHeader, 80, rawTarget);
                }
            }
            throw new IOException("Не удалось определить целевой хост HTTP-запроса: " + rawTarget);
        }

        private static byte[] tryParseIpv4(String host) {
            String[] parts = host.split("\\.", -1);
            if (parts.length != 4) {
                return null;
            }
            byte[] out = new byte[4];
            for (int i = 0; i < 4; i++) {
                if (parts[i].isEmpty() || parts[i].length() > 3) {
                    return null;
                }
                int value;
                try {
                    value = Integer.parseInt(parts[i]);
                } catch (NumberFormatException ignored) {
                    return null;
                }
                if (value < 0 || value > 255) {
                    return null;
                }
                out[i] = (byte) value;
            }
            return out;
        }

        private static byte[] tryParseIpv6(String host) {
            if (host == null || host.indexOf(':') < 0) {
                return null;
            }
            try {
                byte[] address = InetAddress.getByName(host).getAddress();
                return address.length == 16 ? address : null;
            } catch (IOException ignored) {
                return null;
            }
        }

        private static String describeSocks5Error(int code) {
            return switch (code) {
                case 0x01 -> "общая ошибка сервера";
                case 0x02 -> "запрещено правилами прокси";
                case 0x03 -> "сеть недоступна";
                case 0x04 -> "хост недоступен";
                case 0x05 -> "соединение отклонено";
                case 0x06 -> "истекло TTL";
                case 0x07 -> "команда не поддерживается";
                case 0x08 -> "тип адреса не поддерживается";
                default -> "код " + code;
            };
        }

        private static String describeSocks4Error(int code) {
            return switch (code) {
                case 0x5B -> "запрос отклонён или ошибка подключения";
                case 0x5C -> "недоступна служба identd";
                case 0x5D -> "несовпадение userId";
                default -> "код " + code;
            };
        }

        private static void sendError(OutputStream out, int code, String reason) throws IOException {
            out.write(("HTTP/1.1 " + code + " " + reason + "\r\nConnection: close\r\nContent-Length: 0\r\n\r\n")
                .getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
        }

        private static void closeQuietly(Socket socket) {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }
    }
}
