package ru.privatenull.pnauth.config.settings;

import ru.privatenull.pnauth.config.files.SecurityFile;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.config.YamlConfigurations;
import org.pnfolder.pnlibrary.spi.platform.plugin.PlatformOwnership;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.PnAuthConfiguration;
import ru.privatenull.pnauth.security.password.PasswordPolicy;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import org.pnfolder.pnlibrary.api.logging.PnLogger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpSettingsTest {
    @AfterEach
    void resetActiveSettings() {
        HttpSettings.activate(HttpSettings.DIRECT);
        HttpSettings.shutdownBridges();
    }

    @Test
    void parsesValidProxiesAndPreservesPlusAndAtInPasswords() {
        HttpSettings.Proxy plain = HttpSettings.parse("http://1.2.3.4:3128/").orElseThrow();
        assertEquals("1.2.3.4", plain.host());
        assertEquals(3128, plain.port());
        assertFalse(plain.hasLogin());

        HttpSettings.Proxy hostPort = HttpSettings.parse("5.6.7.8:8080").orElseThrow();
        assertEquals("5.6.7.8", hostPort.host());
        assertEquals(8080, hostPort.port());

        HttpSettings.Proxy complex = HttpSettings.parse("http://my_user:p+ss@word%3A1@proxy.example.com:3128").orElseThrow();
        assertEquals("my_user", complex.username());
        assertEquals("p+ss@word:1", complex.password());
        assertEquals("proxy.example.com", complex.host());
        assertEquals(3128, complex.port());
        assertFalse(complex.toString().contains("p+ss"), "toString must mask password");

        HttpSettings.Proxy ipv6 = HttpSettings.parse("http://user:pass@[::1]:3128").orElseThrow();
        assertEquals(HttpSettings.ProxyType.HTTP, ipv6.type());
        assertEquals("[::1]", ipv6.host());
        assertEquals(3128, ipv6.port());

        HttpSettings.Proxy https = HttpSettings.parse("https://u:p@proxy.example.com:443").orElseThrow();
        assertEquals(HttpSettings.ProxyType.HTTPS, https.type());
        assertEquals("https://u:***@proxy.example.com:443", https.toString());

        HttpSettings.Proxy socks5 = HttpSettings.parse("socks5://tguser:tg+pass@1.2.3.4:1080").orElseThrow();
        assertEquals(HttpSettings.ProxyType.SOCKS5, socks5.type());
        assertEquals("tguser", socks5.username());
        assertEquals("tg+pass", socks5.password());
        assertEquals("socks5://tguser:***@1.2.3.4:1080", socks5.toString());

        assertEquals(HttpSettings.ProxyType.SOCKS5, HttpSettings.parse("socks://1.2.3.4:1080").orElseThrow().type());
        assertEquals(HttpSettings.ProxyType.SOCKS5, HttpSettings.parse("socks5h://1.2.3.4:1080").orElseThrow().type());

        HttpSettings.Proxy socks4 = HttpSettings.parse("socks4://botid@1.2.3.4:1080").orElseThrow();
        assertEquals(HttpSettings.ProxyType.SOCKS4, socks4.type());
        assertEquals("botid", socks4.username());
        assertEquals("socks4://botid@1.2.3.4:1080", socks4.toString());
        assertEquals(HttpSettings.ProxyType.SOCKS4, HttpSettings.parse("socks4a://1.2.3.4:1080").orElseThrow().type());

        // Короткий формат хост:порт:логин:пароль (как в прокси-сервисах)
        HttpSettings.Proxy colonHttp = HttpSettings.parse("1.2.3.4:3128:u1:p+ss:1").orElseThrow();
        assertEquals(HttpSettings.ProxyType.HTTP, colonHttp.type());
        assertEquals("1.2.3.4", colonHttp.host());
        assertEquals(3128, colonHttp.port());
        assertEquals("u1", colonHttp.username());
        assertEquals("p+ss:1", colonHttp.password());

        HttpSettings.Proxy colonSocks = HttpSettings.parse("socks5://1.2.3.4:1080:u2:p#2").orElseThrow();
        assertEquals(HttpSettings.ProxyType.SOCKS5, colonSocks.type());
        assertEquals("u2", colonSocks.username());
        assertEquals("p#2", colonSocks.password());

        HttpSettings.Proxy colonIpv6 = HttpSettings.parse("socks5://[::1]:1080:u3:p3").orElseThrow();
        assertEquals("[::1]", colonIpv6.host());
        assertEquals("u3", colonIpv6.username());
        assertEquals("p3", colonIpv6.password());

        assertTrue(HttpSettings.parse("").isEmpty());
        assertTrue(HttpSettings.parse("none").isEmpty());
        assertTrue(HttpSettings.parse("direct").isEmpty());
        assertTrue(HttpSettings.parse("off").isEmpty());
    }

    @Test
    void rejectsUnsupportedSchemesAndInvalidPortsOrPaths() {
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parse("ftp://1.2.3.4:21"));
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parse("socks4://user:pass@1.2.3.4:1080"));
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parse("http://1.2.3.4"));
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parse("http://1.2.3.4:70000"));
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parse("http://1.2.3.4:0"));
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parse("http://1.2.3.4:3128/badpath"));
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parse("http://1.2.3.4:3128?x=1"));
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parse("http://1.2.3.4: 3128"));
    }

    @Test
    void validatesProxyForAndResolvesServiceOverridesAndDirectBypass() {
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parseServiceList(List.of("telegram", "telegran")));
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parseServiceList(List.of("")));
        assertThrows(IllegalArgumentException.class, () -> HttpSettings.parseServices(Map.of("unknown", "1.2.3.4:3128")));

        HttpSettings settings = new HttpSettings(
            HttpSettings.parse("http://user:secret@1.2.3.4:3128"),
            HttpSettings.parseServiceList(List.of("telegram", "vk", "discord", "hub", "downloads")),
            HttpSettings.parseServices(
                Map.of(
                    "telegram", "http://5.6.7.8:3128",
                    "vk", "none",
                    "discord", "${PROXY_PASS}"
                ),
                v -> "${PROXY_PASS}".equals(v) ? "http://u:p@9.9.9.9:8000" : v
            ),
            Duration.ofSeconds(12)
        );

        assertEquals("5.6.7.8", settings.proxyFor(HttpSettings.TELEGRAM).orElseThrow().host());
        assertTrue(settings.proxyFor(HttpSettings.VK).isEmpty(), "none override bypasses global proxy");
        assertEquals("9.9.9.9", settings.proxyFor(HttpSettings.DISCORD).orElseThrow().host());
        assertEquals("1.2.3.4", settings.proxyFor(HttpSettings.HUB).orElseThrow().host());
        assertEquals("1.2.3.4", settings.proxyFor(HttpSettings.DOWNLOADS).orElseThrow().host());
        assertTrue(settings.proxyFor(HttpSettings.LEAK_CHECK).isEmpty(), "not in proxy-for");
        assertFalse(settings.describeActiveSummary().contains("secret"));
    }

    @Test
    void sendsAuthenticatedRequestsThroughHttpProxy() throws Exception {
        String expectedAuth = Base64.getEncoder().encodeToString("u1:p+s@1".getBytes(StandardCharsets.UTF_8));
        AtomicReference<String> receivedAuth = new AtomicReference<>();
        AtomicReference<String> receivedTarget = new AtomicReference<>();

        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            int port = server.getLocalPort();
            // Handle 407 challenge + authenticated retry (JDK HttpClient opens auth retry on a 2nd connection or same socket)
            Thread supervisor = new Thread(() -> {
                for (int attempt = 0; attempt < 2; attempt++) {
                    try (Socket socket = server.accept();
                         BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                         OutputStream out = socket.getOutputStream()) {
                        String requestLine = reader.readLine();
                        if (requestLine == null) {
                            continue;
                        }
                        receivedTarget.set(requestLine);
                        String authHeader = null;
                        String line;
                        while ((line = reader.readLine()) != null && !line.isEmpty()) {
                            if (line.regionMatches(true, 0, "Proxy-Authorization:", 0, "Proxy-Authorization:".length())) {
                                authHeader = line.substring("Proxy-Authorization:".length()).trim();
                            }
                        }
                        receivedAuth.set(authHeader);
                        if (!("Basic " + expectedAuth).equals(authHeader)) {
                            out.write(("HTTP/1.1 407 Proxy Authentication Required\r\n"
                                + "Proxy-Authenticate: Basic realm=\"test\"\r\n"
                                + "Connection: close\r\n"
                                + "Content-Length: 0\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                            out.flush();
                            continue;
                        }
                        byte[] body = "ok-via-proxy".getBytes(StandardCharsets.UTF_8);
                        out.write(("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Length: " + body.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                        out.write(body);
                        out.flush();
                        return;
                    } catch (IOException ignored) {
                        return;
                    }
                }
            }, "mock-http-proxy-auth");
            supervisor.setDaemon(true);
            supervisor.start();

            HttpSettings settings = new HttpSettings(
                HttpSettings.parse("http://u1:p+s@1@127.0.0.1:" + port),
                Set.of(HttpSettings.TELEGRAM),
                Map.of(),
                Duration.ofSeconds(5)
            );
            HttpClient client = settings.client(HttpSettings.TELEGRAM, null).build();
            HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(URI.create("http://example.invalid/ping")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
            );

            assertEquals(200, response.statusCode());
            assertEquals("ok-via-proxy", response.body());
            assertEquals("Basic " + expectedAuth, receivedAuth.get());
            assertTrue(receivedTarget.get().startsWith("GET http://example.invalid/ping "));
        }
    }

    @Test
    void sendsBasicAuthOnHttpsConnectTunnel() throws Exception {
        String expectedAuth = Base64.getEncoder().encodeToString("bot:sec@ret".getBytes(StandardCharsets.UTF_8));
        AtomicReference<String> connectAuth = new AtomicReference<>();
        AtomicReference<String> connectLine = new AtomicReference<>();

        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            int port = server.getLocalPort();
            Thread proxyThread = new Thread(() -> {
                for (int attempt = 0; attempt < 2; attempt++) {
                    try (Socket socket = server.accept();
                         BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                         OutputStream out = socket.getOutputStream()) {
                        String requestLine = reader.readLine();
                        if (requestLine == null) {
                            continue;
                        }
                        connectLine.set(requestLine);
                        String auth = null;
                        String line;
                        while ((line = reader.readLine()) != null && !line.isEmpty()) {
                            if (line.regionMatches(true, 0, "Proxy-Authorization:", 0, "Proxy-Authorization:".length())) {
                                auth = line.substring("Proxy-Authorization:".length()).trim();
                            }
                        }
                        if (!("Basic " + expectedAuth).equals(auth)) {
                            out.write(("HTTP/1.1 407 Proxy Authentication Required\r\n"
                                + "Proxy-Authenticate: Basic realm=\"tunnel\"\r\n"
                                + "Connection: close\r\n"
                                + "Content-Length: 0\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                            out.flush();
                            continue;
                        }
                        connectAuth.set(auth);
                        out.write("HTTP/1.1 502 Stop After Auth Verification\r\nConnection: close\r\nContent-Length: 0\r\n\r\n"
                            .getBytes(StandardCharsets.US_ASCII));
                        out.flush();
                        return;
                    } catch (IOException ignored) {
                        return;
                    }
                }
            }, "mock-connect-proxy");
            proxyThread.setDaemon(true);
            proxyThread.start();

            HttpSettings settings = new HttpSettings(
                HttpSettings.parse("http://bot:sec@ret@127.0.0.1:" + port),
                Set.of(HttpSettings.DISCORD),
                Map.of(),
                Duration.ofSeconds(5)
            );
            HttpClient client = settings.client(HttpSettings.DISCORD, null).build();
            assertThrows(IOException.class, () -> client.send(
                HttpRequest.newBuilder(URI.create("https://discord.invalid/api/v10/users/@me")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
            ));

            assertEquals("Basic " + expectedAuth, connectAuth.get());
            assertTrue(connectLine.get().startsWith("CONNECT discord.invalid:443 "));
        }
    }

    @Test
    void passwordPolicyRebuildsClientWhenActiveHttpSettingsChange() throws Exception {
        String leaked = "ProxyRefreshPass42";
        String hash = HexFormat.of().withUpperCase().formatHex(
            MessageDigest.getInstance("SHA-1").digest(leaked.getBytes(StandardCharsets.UTF_8)));

        List<String> proxyHits = new CopyOnWriteArrayList<>();
        List<String> directHits = new CopyOnWriteArrayList<>();

        HttpServer directServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        directServer.createContext("/range/", exchange -> {
            directHits.add(exchange.getRequestURI().toString());
            byte[] bytes = (hash.substring(5) + ":9\r\n").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        directServer.start();

        try (ServerSocket proxySocket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            int proxyPort = proxySocket.getLocalPort();
            Thread proxyThread = new Thread(() -> {
                try (Socket client = proxySocket.accept();
                     BufferedReader reader = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII));
                     OutputStream out = client.getOutputStream()) {
                    String line = reader.readLine();
                    proxyHits.add(line);
                    String header;
                    while ((header = reader.readLine()) != null && !header.isEmpty()) {
                        // consume remaining headers
                    }
                    byte[] body = (hash.substring(5) + ":5\r\n").getBytes(StandardCharsets.UTF_8);
                    out.write(("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Length: " + body.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    out.write(body);
                    out.flush();
                } catch (IOException ignored) {
                }
            }, "mock-leak-proxy");
            proxyThread.setDaemon(true);
            proxyThread.start();

            // 1. Сначала leak-check идёт через прокси
            HttpSettings proxied = new HttpSettings(
                HttpSettings.parse("http://127.0.0.1:" + proxyPort),
                Set.of(HttpSettings.LEAK_CHECK),
                Map.of(),
                Duration.ofSeconds(3)
            );
            HttpSettings.activate(proxied);
            SecurityFile.Password proxiedRules = leakCheck(
                "http://example.invalid/range/");
            assertEquals(AuthResult.PASSWORD_LEAKED, PasswordPolicy.check(proxiedRules, "Alex", leaked));
            assertEquals(1, proxyHits.size());

            // 2. После перезагрузки настроек (HttpSettings.DIRECT) кэш HttpClient обязан обновиться
            HttpSettings.activate(HttpSettings.DIRECT);
            SecurityFile.Password directRules = leakCheck(
                "http://127.0.0.1:" + directServer.getAddress().getPort() + "/range/");
            assertEquals(AuthResult.PASSWORD_LEAKED, PasswordPolicy.check(directRules, "Alex", leaked));
            assertEquals(1, directHits.size());
        } finally {
            directServer.stop(0);
        }
    }

    @Test
    void loadsAndValidatesNetworkYmlAndMigratesLegacySchema(@TempDir Path dir) throws Exception {
        // 1. Старый формат (proxy-for + service-proxies) автоматически переводится в services
        Files.createDirectories(dir.resolve("network"));
        Files.writeString(dir.resolve("network/proxy.yml"), """
            proxy: 'socks5://user:pass@1.2.3.4:1080'
            proxy-for:
              - telegram
              - vk
              - discord
              - leak-check
              - hub
            service-proxies:
              telegram: 'http://5.6.7.8:3128'
              vk: none
            connect-timeout-seconds: 15
            """);

        YamlConfigurations service = new YamlConfigurations(new PlatformOwnership() {
            @Override
            public Path ownerDataFolder(Object owner) {
                return dir;
            }

            @Override
            public Map<String, String> ownerDetails(Object owner) {
                return Map.of("id", "pnauth-test");
            }
        });
        try {
            PnAuthConfiguration config = new PnAuthConfiguration(
                service.scope(this),
                dir.resolve("config.yml"),
                (PnLogger) null
            );
            AuthConfig loaded = config.load();
            assertEquals(HttpSettings.ProxyType.SOCKS5, loaded.http().proxy().orElseThrow().type());
            assertEquals("1.2.3.4", loaded.http().proxy().orElseThrow().host());
            assertEquals("5.6.7.8", loaded.http().proxyFor(HttpSettings.TELEGRAM).orElseThrow().host());
            assertTrue(loaded.http().proxyFor(HttpSettings.VK).isEmpty());
            assertEquals("1.2.3.4", loaded.http().proxyFor(HttpSettings.HUB).orElseThrow().host());
            assertEquals(Duration.ofSeconds(15), loaded.http().connectTimeout());

            String migratedYaml = Files.readString(dir.resolve("network.yml"));
            assertTrue(migratedYaml.contains("services:"), migratedYaml);
            assertTrue(migratedYaml.contains("timeout: 15s"), migratedYaml);
            assertFalse(migratedYaml.contains("proxy-for:"));
            assertFalse(migratedYaml.contains("service-proxies:"));
            assertFalse(Files.exists(dir.resolve("network")));

            // 2. Понятный формат services с булевыми true / false без кавычек и персональным прокси
            Files.writeString(dir.resolve("network.yml"), """
                proxy:
                  address: '1.2.3.4:1080:main:pw'
                  services:
                    telegram: 'socks5://5.6.7.8:1080:tg:tgpass'
                    discord: true
                    vk: false
                    leak-check: true
                    hub: false
                    downloads: true
                  timeout: 12s
                """);
            AuthConfig reloaded = config.reload();
            assertEquals(HttpSettings.ProxyType.SOCKS5, reloaded.http().proxyFor(HttpSettings.TELEGRAM).orElseThrow().type());
            assertEquals("5.6.7.8", reloaded.http().proxyFor(HttpSettings.TELEGRAM).orElseThrow().host());
            assertEquals("1.2.3.4", reloaded.http().proxyFor(HttpSettings.DISCORD).orElseThrow().host());
            assertTrue(reloaded.http().proxyFor(HttpSettings.VK).isEmpty());
            assertTrue(reloaded.http().proxyFor(HttpSettings.HUB).isEmpty());
            assertEquals(Duration.ofSeconds(12), reloaded.http().connectTimeout());
            assertEquals("5.6.7.8", HttpSettings.loadQuick(dir.resolve("network.yml")).proxyFor(HttpSettings.TELEGRAM)
                .orElseThrow().host());

            // 3. Ошибки в services и timeout отклоняются при reload
            Files.writeString(dir.resolve("network.yml"), """
                proxy:
                  services:
                    telegram: 'socks4://user:password@1.2.3.4:1080'
                """);
            assertThrows(IOException.class, config::reload);

            Files.writeString(dir.resolve("network.yml"), """
                proxy:
                  services:
                    telegram: auto
                  timeout: 0s
                """);
            assertThrows(IOException.class, config::reload);
        } finally {
            service.close();
        }
    }

    @Test
    void routesHttpAndHttpsConnectThroughAuthenticatedSocks5Proxy() throws Exception {
        HttpServer target = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        target.createContext("/tg", exchange -> {
            byte[] bytes = "socks5-ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        target.start();

        AtomicReference<String> seenUser = new AtomicReference<>();
        AtomicReference<String> seenPass = new AtomicReference<>();
        AtomicReference<String> seenHttpsDomain = new AtomicReference<>();

        try (ServerSocket socksServer = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))) {
            int socksPort = socksServer.getLocalPort();
            Thread socksThread = new Thread(() -> {
                for (int i = 0; i < 2; i++) {
                    try {
                        Socket client = socksServer.accept();
                        handleMockSocks5(client, seenUser, seenPass, seenHttpsDomain);
                    } catch (IOException ignored) {
                        return;
                    }
                }
            }, "mock-socks5");
            socksThread.setDaemon(true);
            socksThread.start();

            HttpSettings settings = new HttpSettings(
                HttpSettings.parse("socks5://tg:s5+pass@127.0.0.1:" + socksPort),
                Set.of(HttpSettings.TELEGRAM),
                Map.of(),
                Duration.ofSeconds(5)
            );
            HttpClient client = settings.client(HttpSettings.TELEGRAM, null).build();

            // 1. Полноценный HTTP-запрос через SOCKS5 с авторизацией
            HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + target.getAddress().getPort() + "/tg")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, response.statusCode());
            assertEquals("socks5-ok", response.body());
            assertEquals("tg", seenUser.get());
            assertEquals("s5+pass", seenPass.get());

            // 2. HTTPS CONNECT-запрос должен передавать домен через ATYP=0x03 (DNS на стороне прокси)
            assertThrows(IOException.class, () -> client.send(
                HttpRequest.newBuilder(URI.create("https://api.telegram.invalid/bot/getMe")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
            ));
            assertEquals("api.telegram.invalid:443", seenHttpsDomain.get());
        } finally {
            target.stop(0);
        }
    }

    @Test
    void routesHttpThroughSocks4ProxyWithUserId() throws Exception {
        HttpServer target = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        target.createContext("/vk", exchange -> {
            byte[] bytes = "socks4-ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        target.start();

        AtomicReference<String> seenUserId = new AtomicReference<>();
        try (ServerSocket socksServer = new ServerSocket(0, 2, InetAddress.getByName("127.0.0.1"))) {
            int socksPort = socksServer.getLocalPort();
            Thread socksThread = new Thread(() -> {
                try (Socket client = socksServer.accept()) {
                    DataInputStream in = new DataInputStream(client.getInputStream());
                    OutputStream out = client.getOutputStream();
                    int ver = in.readUnsignedByte();
                    int cmd = in.readUnsignedByte();
                    int dstPort = in.readUnsignedShort();
                    byte[] ip = new byte[4];
                    in.readFully(ip);
                    StringBuilder uid = new StringBuilder();
                    int b;
                    while ((b = in.readUnsignedByte()) != 0) {
                        uid.append((char) b);
                    }
                    seenUserId.set(uid.toString());
                    if (ver != 0x04 || cmd != 0x01) {
                        out.write(new byte[]{0x00, 0x5B, 0, 0, 0, 0, 0, 0});
                        return;
                    }
                    try (Socket upstream = new Socket(InetAddress.getByAddress(ip), dstPort)) {
                        out.write(new byte[]{0x00, 0x5A, 0, 0, 0, 0, 0, 0});
                        out.flush();
                        Thread pipeUp = new Thread(() -> transfer(client, upstream));
                        pipeUp.setDaemon(true);
                        pipeUp.start();
                        transfer(upstream, client);
                    }
                } catch (IOException ignored) {
                }
            }, "mock-socks4");
            socksThread.setDaemon(true);
            socksThread.start();

            HttpSettings settings = new HttpSettings(
                HttpSettings.parse("socks4://vkbot@127.0.0.1:" + socksPort),
                Set.of(HttpSettings.VK),
                Map.of(),
                Duration.ofSeconds(5)
            );
            HttpResponse<String> response = settings.client(HttpSettings.VK, null).build().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + target.getAddress().getPort() + "/vk")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, response.statusCode());
            assertEquals("socks4-ok", response.body());
            assertEquals("vkbot", seenUserId.get());
        } finally {
            target.stop(0);
        }
    }

    private static void handleMockSocks5(
        Socket client,
        AtomicReference<String> seenUser,
        AtomicReference<String> seenPass,
        AtomicReference<String> seenHttpsDomain
    ) throws IOException {
        try (client) {
            DataInputStream in = new DataInputStream(client.getInputStream());
            OutputStream out = client.getOutputStream();
            in.readUnsignedByte(); // VER
            int nMethods = in.readUnsignedByte();
            in.readFully(new byte[nMethods]);
            out.write(new byte[]{0x05, 0x02}); // username/password auth
            out.flush();

            in.readUnsignedByte(); // 0x01
            int uLen = in.readUnsignedByte();
            byte[] uBytes = new byte[uLen];
            in.readFully(uBytes);
            int pLen = in.readUnsignedByte();
            byte[] pBytes = new byte[pLen];
            in.readFully(pBytes);
            seenUser.set(new String(uBytes, StandardCharsets.UTF_8));
            seenPass.set(new String(pBytes, StandardCharsets.UTF_8));
            out.write(new byte[]{0x01, 0x00});
            out.flush();

            in.readUnsignedByte(); // VER
            in.readUnsignedByte(); // CMD CONNECT
            in.readUnsignedByte(); // RSV
            int atyp = in.readUnsignedByte();
            if (atyp == 0x03) {
                int len = in.readUnsignedByte();
                byte[] dom = new byte[len];
                in.readFully(dom);
                int dstPort = in.readUnsignedShort();
                seenHttpsDomain.set(new String(dom, StandardCharsets.UTF_8) + ":" + dstPort);
                // Отвечаем успехом и сразу закрываем, чтобы проверить завершение SOCKS5 CONNECT с доменом
                out.write(new byte[]{0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1, 0, 0});
                out.flush();
                return;
            }
            byte[] ip = new byte[4];
            in.readFully(ip);
            int dstPort = in.readUnsignedShort();
            try (Socket upstream = new Socket(InetAddress.getByAddress(ip), dstPort)) {
                out.write(new byte[]{0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1, 0, 0});
                out.flush();
                Thread up = new Thread(() -> transfer(client, upstream));
                up.setDaemon(true);
                up.start();
                transfer(upstream, client);
            }
        }
    }

    private static void transfer(Socket from, Socket to) {
        try {
            byte[] buf = new byte[4096];
            int r;
            while ((r = from.getInputStream().read(buf)) != -1) {
                to.getOutputStream().write(buf, 0, r);
                to.getOutputStream().flush();
            }
        } catch (IOException ignored) {
        }
    }

    @Test
    void injectsCustomProxyHeadersAndRejectsInvalidHeaderInputs() throws Exception {
        assertThrows(IllegalArgumentException.class,
            () -> HttpSettings.parseHeaders(Map.of("Bad Header", "1"), null));
        assertThrows(IllegalArgumentException.class,
            () -> HttpSettings.parseHeaders(Map.of("X-Token", "ok\r\nEvil: 1"), null));

        AtomicReference<String> seenBearer = new AtomicReference<>();
        AtomicReference<String> seenCustom = new AtomicReference<>();

        try (ServerSocket proxy = new ServerSocket(0, 2, InetAddress.getByName("127.0.0.1"))) {
            Thread worker = new Thread(() -> {
                for (int i = 0; i < 2; i++) {
                    try (Socket client = proxy.accept();
                         BufferedReader reader = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII));
                         OutputStream out = client.getOutputStream()) {
                        String req = reader.readLine();
                        String line;
                        while ((line = reader.readLine()) != null && !line.isEmpty()) {
                            if (line.regionMatches(true, 0, "Proxy-Authorization:", 0, "Proxy-Authorization:".length())) {
                                seenBearer.set(line.substring("Proxy-Authorization:".length()).trim());
                            } else if (line.regionMatches(true, 0, "X-Proxy-Region:", 0, "X-Proxy-Region:".length())) {
                                seenCustom.set(line.substring("X-Proxy-Region:".length()).trim());
                            }
                        }
                        if (req != null && req.startsWith("CONNECT ")) {
                            out.write("HTTP/1.1 502 Verified Headers\r\nConnection: close\r\nContent-Length: 0\r\n\r\n"
                                .getBytes(StandardCharsets.US_ASCII));
                        } else {
                            byte[] body = "headers-ok".getBytes(StandardCharsets.UTF_8);
                            out.write(("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Length: " + body.length + "\r\n\r\n")
                                .getBytes(StandardCharsets.US_ASCII));
                            out.write(body);
                        }
                        out.flush();
                    } catch (IOException ignored) {
                        return;
                    }
                }
            }, "mock-http-custom-headers");
            worker.setDaemon(true);
            worker.start();

            HttpSettings settings = new HttpSettings(
                HttpSettings.parse("http://127.0.0.1:" + proxy.getLocalPort()),
                Set.of(HttpSettings.TELEGRAM),
                Map.of(),
                Duration.ofSeconds(5),
                HttpSettings.parseHeaders(
                    Map.of("Proxy-Authorization", "Bearer my-secret", "X-Proxy-Region", "eu-central"),
                    null
                )
            );
            HttpClient client = settings.client(HttpSettings.TELEGRAM, null).build();

            HttpResponse<String> httpResp = client.send(
                HttpRequest.newBuilder(URI.create("http://example.invalid/headers")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, httpResp.statusCode());
            assertEquals("headers-ok", httpResp.body());
            assertEquals("Bearer my-secret", seenBearer.get());
            assertEquals("eu-central", seenCustom.get());

            seenBearer.set(null);
            seenCustom.set(null);
            assertThrows(IOException.class, () -> client.send(
                HttpRequest.newBuilder(URI.create("https://api.telegram.invalid/bot/getMe")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
            ));
            assertEquals("Bearer my-secret", seenBearer.get());
            assertEquals("eu-central", seenCustom.get());
        }
    }

    private static SecurityFile.Password leakCheck(String url) {
        SecurityFile.Password rules = SecurityFile.plain().PASSWORD;
        rules.LEAKS.CHECK_ON_REGISTER = true;
        rules.LEAKS.URL = url;
        rules.LEAKS.FALLBACK_URL = "";
        rules.LEAKS.TIMEOUT = Duration.ofSeconds(2);
        return rules;
    }
}
