package ru.privatenull.pnauth.config.settings;

import ru.privatenull.pnauth.config.SecretResolver;
import ru.privatenull.pnauth.config.yaml.SafeYaml;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.Authenticator;
import java.net.InetSocketAddress;
import java.net.PasswordAuthentication;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import ru.privatenull.pnauth.config.AuthConfig;

/**
 * Исходящие HTTP-запросы pnAuth из {@code config.yml → network.proxy}: прокси и таймаут подключения.
 * Нужен, когда Telegram, Discord или другой сервис недоступен с машины сервера напрямую.
 *
 * @param proxy          общий прокси; пусто — без прокси
 * @param services       какие сервисы ходят через общий прокси
 * @param serviceProxies свой прокси для сервиса; перекрывает общий, {@code none} — напрямую
 * @param connectTimeout сколько ждать подключения
 */
public record HttpSettings(Optional<Proxy> proxy, Set<String> services, Map<String, Optional<Proxy>> serviceProxies,
                           Duration connectTimeout, Map<String, String> proxyHeaders) {
    public HttpSettings(Optional<Proxy> proxy, Set<String> services, Map<String, Optional<Proxy>> serviceProxies,
                        Duration connectTimeout) {
        this(proxy, services, serviceProxies, connectTimeout, Map.of());
    }
    public static final String TELEGRAM = "telegram";
    public static final String VK = "vk";
    public static final String DISCORD = "discord";
    public static final String LEAK_CHECK = "leak-check";
    public static final String HUB = "hub";
    public static final String DOWNLOADS = "downloads";

    /** Сервисы, которые можно пустить через прокси. */
    public static final Set<String> KNOWN = Set.of(TELEGRAM, VK, DISCORD, LEAK_CHECK, HUB, DOWNLOADS);

    private static final String TUNNEL_DISABLED_SCHEMES_PROP = "jdk.http.auth.tunneling.disabledSchemes";

    static {
        // Свойство должно быть выставлено до первой инициализации HttpClient в JVM, иначе JDK кэширует запрет Basic.
        ensureProxyTunnelingAllowed();
    }

    private static volatile HttpSettings active;

    /** Настройки сети из config.yml → network, которые сейчас действуют. */
    public static HttpSettings active() {
        HttpSettings current = active;
        return current != null ? current : DIRECT;
    }

    public static void activate(HttpSettings settings) {
        if (settings != null && settings.hasLoginProxy()) {
            ensureProxyTunnelingAllowed();
        }
        active = settings;
        ProxyTunnelBridge.retainFor(settings);
    }

    /** Останавливает локальные мосты прокси при полном выключении плагина. */
    public static void shutdownBridges() {
        ProxyTunnelBridge.closeAll();
    }

    public static final HttpSettings DIRECT = new HttpSettings(Optional.empty(), Set.of(), Map.of(), Duration.ofSeconds(10));

    /** Поддерживаемые разновидности исходящего прокси. */
    public enum ProxyType {
        HTTP("http"),
        HTTPS("https"),
        SOCKS4("socks4"),
        SOCKS5("socks5");

        private final String scheme;

        ProxyType(String scheme) {
            this.scheme = scheme;
        }

        public String scheme() {
            return scheme;
        }
    }

    /**
     * Настройка прокси. HTTP/HTTPS-прокси туннелируют трафик через {@code CONNECT},
     * а {@code SOCKS4/4a} и {@code SOCKS5} автоматически работают через локальный мост {@link ProxyTunnelBridge}.
     */
    public record Proxy(ProxyType type, String host, int port, String username, String password) {
        public Proxy(String host, int port, String username, String password) {
            this(ProxyType.HTTP, host, port, username, password);
        }

        public Proxy {
            if (type == null) {
                type = ProxyType.HTTP;
            }
            if (host == null || host.isBlank()) {
                throw new IllegalArgumentException("У прокси не указан адрес хоста.");
            }
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Порт прокси должен быть в диапазоне 1..65535 (сейчас: " + port + ").");
            }
            host = host.trim();
            username = username != null ? username : "";
            password = password != null ? password : "";
            if (type == ProxyType.SOCKS4 && !password.isEmpty()) {
                throw new IllegalArgumentException("Протокол SOCKS4 не поддерживает пароль (доступен только userId: socks4://user@хост:порт). "
                    + "Для пароля используйте socks5://логин:пароль@хост:порт.");
            }
            if (type == ProxyType.SOCKS5
                && (username.getBytes(StandardCharsets.UTF_8).length > 255
                || password.getBytes(StandardCharsets.UTF_8).length > 255)) {
                throw new IllegalArgumentException("Логин и пароль SOCKS5 не должны превышать 255 байт.");
            }
        }

        public boolean hasLogin() {
            return !username.isEmpty() || !password.isEmpty();
        }

        @Override
        public String toString() {
            String auth = hasLogin() ? (!username.isEmpty() ? username : "user") + (password.isEmpty() ? "@" : ":***@") : "";
            return type.scheme() + "://" + auth + host + ":" + port;
        }
    }

    public HttpSettings {
        proxy = proxy != null ? proxy : Optional.empty();
        services = services == null ? Set.of() : services.stream()
            .filter(name -> name != null && !name.isBlank())
            .map(name -> name.trim().toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());
        serviceProxies = serviceProxies == null ? Map.of() : Map.copyOf(serviceProxies);
        connectTimeout = connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()
            ? Duration.ofSeconds(10) : connectTimeout;
        proxyHeaders = proxyHeaders == null || proxyHeaders.isEmpty() ? Map.of() : Map.copyOf(proxyHeaders);
    }

    /** Есть ли хотя бы один активный прокси (общий с сервисами или персональный). */
    public boolean hasConfiguredProxy() {
        if (proxy.isPresent() && !services.isEmpty()) {
            return true;
        }
        return serviceProxies.values().stream().anyMatch(Optional::isPresent);
    }

    /** Прокси для сервиса: свой, общий или никакого. */
    public Optional<Proxy> proxyFor(String service) {
        if (service == null || service.isBlank()) {
            return Optional.empty();
        }
        String name = service.trim().toLowerCase(Locale.ROOT);
        Optional<Proxy> own = serviceProxies.get(name);
        if (own != null) {
            return own;
        }
        return services.contains(name) ? proxy : Optional.empty();
    }

    /** Человекочитаемое описание маршрута для логов (пароль скрыт). */
    public String describeRoute(String service) {
        return proxyFor(service).map(Proxy::toString).orElse("напрямую");
    }

    /** Краткая сводка активных прокси для лога запуска/перезагрузки (без секретов). */
    public String describeActiveSummary() {
        List<String> routes = new ArrayList<>();
        for (String name : KNOWN.stream().sorted().toList()) {
            proxyFor(name).ifPresent(p -> routes.add(name + " -> " + p));
        }
        if (routes.isEmpty()) {
            return "напрямую (таймаут " + connectTimeout.toSeconds() + "с)";
        }
        return String.join(", ", routes) + " (таймаут " + connectTimeout.toSeconds() + "с)";
    }

    /** Клиент для сервиса с прокси и таймаутом из настроек. */
    public HttpClient.Builder client(String service, Executor executor) {
        HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(connectTimeout);
        if (executor != null) {
            builder.executor(executor);
        }
        proxyFor(service).ifPresent(selected -> {
            if (!ProxyTunnelBridge.needsBridge(selected, proxyHeaders)) {
                // Динамический ProxySelector резолвит доменное имя прокси при каждом новом подключении,
                // а не кэширует IP навсегда в момент старта бота.
                builder.proxy(new ProxySelector() {
                    @Override
                    public List<java.net.Proxy> select(URI uri) {
                        return List.of(new java.net.Proxy(
                            java.net.Proxy.Type.HTTP,
                            new InetSocketAddress(selected.host(), selected.port())
                        ));
                    }

                    @Override
                    public void connectFailed(URI uri, SocketAddress sa, IOException ioe) {
                    }
                });
                if (selected.hasLogin()) {
                    ensureProxyTunnelingAllowed();
                    builder.authenticator(new Authenticator() {
                        @Override
                        protected PasswordAuthentication getPasswordAuthentication() {
                            return getRequestorType() == RequestorType.PROXY
                                ? new PasswordAuthentication(selected.username(), selected.password().toCharArray())
                                : null;
                        }
                    });
                }
            } else {
                InetSocketAddress relayAddress = ProxyTunnelBridge.acquire(selected, proxyHeaders, connectTimeout);
                builder.proxy(ProxySelector.of(relayAddress));
            }
        });
        return builder;
    }

    /**
     * Быстрое чтение {@code config.yml → network} до полной инициализации ConfigScope (например, при загрузке PacketEvents).
     * Поддерживает как актуальный блок {@code services}, так и старые {@code proxy-for} / {@code service-proxies}.
     */
    public static HttpSettings loadQuick(Path networkFile) {
        if (networkFile == null || !Files.isRegularFile(networkFile)) {
            return DIRECT;
        }
        try {
            Object loaded = SafeYaml.create().load(Files.readString(networkFile, StandardCharsets.UTF_8));
            if (!(loaded instanceof Map<?, ?> root)) {
                return DIRECT;
            }
            Map<?, ?> map = root;
            // config.yml: настройки прокси лежат в network.proxy.
            if (root.get("network") instanceof Map<?, ?> network) {
                root = network;
                map = network;
            }
            // всё внутри секции proxy (address, timeout, headers, services).
            if (root.get("proxy") instanceof Map<?, ?> section) {
                Map<Object, Object> flat = new LinkedHashMap<>();
                flat.put("proxy", section.get("address"));
                Object time = section.get("timeout");
                flat.put("connect-timeout-seconds", time == null ? null
                    : AuthConfig.parseDuration(String.valueOf(time)).toSeconds());
                flat.put("proxy-headers", section.get("headers"));
                flat.put("services", section.get("services"));
                map = flat;
            }
            String rawProxy = map.get("proxy") != null ? String.valueOf(map.get("proxy")) : "";
            Optional<Proxy> globalProxy = parse(SecretResolver.resolve(rawProxy));

            int timeoutSeconds = 10;
            Object rawTimeout = map.get("connect-timeout-seconds");
            if (rawTimeout instanceof Number num) {
                timeoutSeconds = Math.max(1, num.intValue());
            } else if (rawTimeout != null) {
                try {
                    timeoutSeconds = Math.max(1, Integer.parseInt(String.valueOf(rawTimeout).trim()));
                } catch (NumberFormatException ignored) {
                    timeoutSeconds = 10;
                }
            }
            Duration timeout = Duration.ofSeconds(timeoutSeconds);
            Map<String, String> headers = Map.of();
            if (map.get("proxy-headers") instanceof Map<?, ?> rawHeaders) {
                Map<String, String> collected = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : rawHeaders.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        collected.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
                    }
                }
                headers = parseHeaders(collected, SecretResolver::resolve);
            }

            if (map.get("services") instanceof Map<?, ?> rawServices) {
                Map<String, String> routes = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : rawServices.entrySet()) {
                    if (entry.getKey() != null) {
                        routes.put(
                            String.valueOf(entry.getKey()),
                            entry.getValue() != null ? String.valueOf(entry.getValue()) : "auto"
                        );
                    }
                }
                return fromRoutes(globalProxy, routes, SecretResolver::resolve, timeout, headers);
            }

            Set<String> forServices = new LinkedHashSet<>();
            if (map.get("proxy-for") instanceof Collection<?> list) {
                List<String> items = new ArrayList<>(list.size());
                for (Object item : list) {
                    if (item != null) {
                        items.add(String.valueOf(item));
                    }
                }
                forServices.addAll(parseServiceList(items));
            } else {
                forServices.addAll(Set.of(TELEGRAM, DISCORD, LEAK_CHECK, DOWNLOADS));
            }

            Map<String, String> rawOverrides = new LinkedHashMap<>();
            if (map.get("service-proxies") instanceof Map<?, ?> overrides) {
                for (Map.Entry<?, ?> entry : overrides.entrySet()) {
                    if (entry.getKey() != null) {
                        rawOverrides.put(
                            String.valueOf(entry.getKey()),
                            entry.getValue() != null ? String.valueOf(entry.getValue()) : ""
                        );
                    }
                }
            }
            Map<String, Optional<Proxy>> serviceProxies = parseServices(rawOverrides, SecretResolver::resolve);
            return new HttpSettings(globalProxy, forServices, serviceProxies, timeout, headers);
        } catch (RuntimeException | IOException ignored) {
            return DIRECT;
        }
    }

    /**
     * Разбирает адрес прокси:
     * <ul>
     *   <li>URL-формат: {@code http://}, {@code https://}, {@code socks5://} ({@code socks://}, {@code socks5h://}), 
     *       {@code socks4://} ({@code socks4a://})</li>
     *   <li>Короткий формат из панелей прокси: {@code [схема://]хост:порт:логин:пароль} или {@code [схема://][ipv6]:порт:логин:пароль}</li>
     *   <li>Пусто / {@code none} / {@code direct} / {@code off} — напрямую</li>
     * </ul>
     *
     * @throws IllegalArgumentException если адрес нельзя разобрать
     */
    public static Optional<Proxy> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || "none".equalsIgnoreCase(trimmed)
            || "direct".equalsIgnoreCase(trimmed) || "off".equalsIgnoreCase(trimmed)
            || "false".equalsIgnoreCase(trimmed) || "no".equalsIgnoreCase(trimmed)) {
            return Optional.empty();
        }
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                throw new IllegalArgumentException("Адрес прокси не должен содержать пробелы. Пример: socks5://user:pass@1.2.3.4:1080.");
            }
        }
        ProxyType type = ProxyType.HTTP;
        String authority;
        int schemeSeparator = trimmed.indexOf("://");
        if (schemeSeparator >= 0) {
            String scheme = trimmed.substring(0, schemeSeparator).toLowerCase(Locale.ROOT);
            type = switch (scheme) {
                case "http" -> ProxyType.HTTP;
                case "https" -> ProxyType.HTTPS;
                case "socks", "socks5", "socks5h" -> ProxyType.SOCKS5;
                case "socks4", "socks4a" -> ProxyType.SOCKS4;
                default -> throw new IllegalArgumentException(
                    "Неизвестный тип прокси '" + scheme + "'. Поддерживаются: http, https, socks5, socks4."
                );
            };
            authority = trimmed.substring(schemeSeparator + 3);
        } else {
            authority = trimmed;
        }
        if (authority.endsWith("/")) {
            authority = authority.substring(0, authority.length() - 1);
        }
        if (authority.isEmpty()) {
            throw new IllegalArgumentException("У прокси не указан адрес и порт. Пример: socks5://1.2.3.4:1080.");
        }

        String user = "";
        String password = "";
        String host;
        String portText;
        int at = authority.lastIndexOf('@');
        if (at >= 0) {
            String userInfo = authority.substring(0, at);
            String endpoint = authority.substring(at + 1);
            int colon = userInfo.indexOf(':');
            user = decodePercent(colon >= 0 ? userInfo.substring(0, colon) : userInfo);
            password = colon >= 0 ? decodePercent(userInfo.substring(colon + 1)) : "";

            rejectUrlSuffix(endpoint);
            if (endpoint.startsWith("[")) {
                int close = endpoint.indexOf(']');
                if (close <= 1 || close + 2 >= endpoint.length() || endpoint.charAt(close + 1) != ':') {
                    throw new IllegalArgumentException("У IPv6-прокси нужен порт после скобок. Пример: http://[::1]:3128.");
                }
                host = endpoint.substring(0, close + 1);
                portText = endpoint.substring(close + 2);
            } else {
                int split = endpoint.lastIndexOf(':');
                if (split <= 0 || endpoint.indexOf(':') != split) {
                    throw new IllegalArgumentException("У прокси нужен адрес и порт. Пример: http://1.2.3.4:3128.");
                }
                host = endpoint.substring(0, split);
                portText = endpoint.substring(split + 1);
            }
        } else if (authority.startsWith("[")) {
            int close = authority.indexOf(']');
            if (close <= 1 || close + 2 >= authority.length() || authority.charAt(close + 1) != ':') {
                throw new IllegalArgumentException("У IPv6-прокси нужен порт после скобок. Пример: socks5://[::1]:1080.");
            }
            host = authority.substring(0, close + 1);
            String tail = authority.substring(close + 2);
            String[] tailParts = tail.split(":", 3);
            portText = tailParts[0];
            rejectUrlSuffix(portText);
            if (tailParts.length >= 2) {
                user = decodePercent(tailParts[1]);
                password = tailParts.length == 3 ? decodePercent(tailParts[2]) : "";
            }
        } else {
            String[] parts = authority.split(":", 4);
            if (parts.length == 2) {
                host = parts[0];
                portText = parts[1];
                rejectUrlSuffix(host);
                rejectUrlSuffix(portText);
            } else if (parts.length >= 3 && isValidPortDigits(parts[1])) {
                // Короткий формат прокси-сервисов: хост:порт:логин[:пароль]
                host = parts[0];
                portText = parts[1];
                rejectUrlSuffix(host);
                user = decodePercent(parts[2]);
                password = parts.length > 3 ? decodePercent(parts[3]) : "";
            } else {
                throw new IllegalArgumentException(
                    "У прокси нужен адрес и порт (для IPv6 используйте скобки). Пример: socks5://1.2.3.4:1080 или 1.2.3.4:3128:логин:пароль."
                );
            }
        }

        if (host.isBlank() || (host.contains("[") && !host.startsWith("["))) {
            throw new IllegalArgumentException("Некорректный хост прокси '" + host + "'. Пример: http://1.2.3.4:3128.");
        }
        int port = parsePort(portText);
        return Optional.of(new Proxy(type, host, port, user, password));
    }

    /**
     * Собирает настройки из карты маршрутов {@code services}:
     * {@code true}/{@code auto}/{@code yes}/{@code on} — использовать общий {@code proxy},
     * {@code false}/{@code direct}/{@code none}/{@code off} — напрямую,
     * иначе — свой прокси для этого сервиса.
     */
    public static HttpSettings fromRoutes(
        Optional<Proxy> globalProxy,
        Map<String, String> routes,
        UnaryOperator<String> valueResolver,
        Duration connectTimeout
    ) {
        return fromRoutes(globalProxy, routes, valueResolver, connectTimeout, Map.of());
    }

    /**
     * То же самое с дополнительными HTTP-заголовками прокси ({@code proxy-headers}).
     */
    public static HttpSettings fromRoutes(
        Optional<Proxy> globalProxy,
        Map<String, String> routes,
        UnaryOperator<String> valueResolver,
        Duration connectTimeout,
        Map<String, String> proxyHeaders
    ) {
        Set<String> autoServices = new LinkedHashSet<>();
        Map<String, Optional<Proxy>> overrides = new LinkedHashMap<>();
        UnaryOperator<String> resolver = valueResolver != null ? valueResolver : UnaryOperator.identity();
        if (routes != null) {
            routes.forEach((service, rawValue) -> {
                if (service == null || service.isBlank()) {
                    throw new IllegalArgumentException("Пустое имя сервиса в services. Доступны: " + knownList() + ".");
                }
                String name = service.trim().toLowerCase(Locale.ROOT);
                if (!KNOWN.contains(name)) {
                    throw new IllegalArgumentException("Неизвестный сервис '" + service + "' в services. Доступны: " + knownList() + ".");
                }
                String value = rawValue == null ? "true" : rawValue.trim();
                if (value.isEmpty() || "true".equalsIgnoreCase(value) || "auto".equalsIgnoreCase(value)
                    || "yes".equalsIgnoreCase(value) || "on".equalsIgnoreCase(value)) {
                    autoServices.add(name);
                    return;
                }
                if ("false".equalsIgnoreCase(value) || "direct".equalsIgnoreCase(value)
                    || "none".equalsIgnoreCase(value) || "off".equalsIgnoreCase(value) || "no".equalsIgnoreCase(value)) {
                    overrides.put(name, Optional.empty());
                    return;
                }
                String resolved = resolver.apply(value);
                Optional<Proxy> own = parse(resolved);
                if (own.isEmpty()) {
                    overrides.put(name, Optional.empty());
                } else {
                    overrides.put(name, own);
                }
            });
        }
        return new HttpSettings(globalProxy, autoServices, overrides, connectTimeout, proxyHeaders);
    }

    /** Проверяет и резолвит заголовки для HTTP/HTTPS-прокси (запрещает CRLF и пустые имена). */
    public static Map<String, String> parseHeaders(Map<String, String> values, UnaryOperator<String> valueResolver) {
        if (values == null || values.isEmpty()) {
            return Map.of();
        }
        UnaryOperator<String> resolver = valueResolver != null ? valueResolver : UnaryOperator.identity();
        Map<String, String> result = new LinkedHashMap<>();
        values.forEach((rawName, rawVal) -> {
            if (rawName == null || rawName.isBlank()) {
                throw new IllegalArgumentException("Пустое имя заголовка в proxy-headers.");
            }
            String name = rawName.trim();
            for (int i = 0; i < name.length(); i++) {
                char c = name.charAt(i);
                if (c <= 32 || c == ':' || c >= 127) {
                    throw new IllegalArgumentException("Недопустимое имя заголовка '" + name + "' в proxy-headers.");
                }
            }
            String val = resolver.apply(rawVal != null ? rawVal : "");
            for (int i = 0; i < val.length(); i++) {
                char c = val.charAt(i);
                if (c == '\r' || c == '\n' || c == '\0') {
                    throw new IllegalArgumentException("Недопустимый перенос строки в значении заголовка '" + name + "' (proxy-headers).");
                }
            }
            result.put(name, val);
        });
        return Map.copyOf(result);
    }

    private static void rejectUrlSuffix(String part) {
        if (part.indexOf('/') >= 0 || part.indexOf('?') >= 0 || part.indexOf('#') >= 0) {
            throw new IllegalArgumentException("Лишний путь или параметр в адресе прокси '" + part
                + "'. Если в пароле есть символы #, ? или /, используйте формат хост:порт:логин:пароль или %23, %3F, %2F.");
        }
    }

    private static boolean isValidPortDigits(String value) {
        if (value == null || value.isEmpty() || value.length() > 5) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        int parsed = Integer.parseInt(value);
        return parsed >= 1 && parsed <= 65535;
    }

    private static int parsePort(String portText) {
        int port;
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("Некорректный порт прокси '" + portText + "'. Укажите число от 1 до 65535.", error);
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Порт прокси должен быть от 1 до 65535 (сейчас: " + port + ").");
        }
        return port;
    }

    /** Разбирает и проверяет список {@code proxy-for}; опечатка или пустая запись вызывает понятную ошибку. */
    public static Set<String> parseServiceList(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String item : values) {
            if (item == null || item.isBlank()) {
                throw new IllegalArgumentException("Пустое значение в proxy-for. Доступны: " + knownList() + ".");
            }
            String name = item.trim().toLowerCase(Locale.ROOT);
            if (!KNOWN.contains(name)) {
                throw new IllegalArgumentException("Неизвестный сервис '" + item + "' в proxy-for. Доступны: " + knownList() + ".");
            }
            result.add(name);
        }
        return Set.copyOf(result);
    }

    /** Разбирает свои прокси сервисов; неизвестный сервис — ошибка, чтобы опечатка не прошла молча. */
    public static Map<String, Optional<Proxy>> parseServices(Map<String, String> values) {
        return parseServices(values, UnaryOperator.identity());
    }

    /** То же самое с резолвером секретов {@code ${ENV:NAME}} для значений карты. */
    public static Map<String, Optional<Proxy>> parseServices(Map<String, String> values, UnaryOperator<String> valueResolver) {
        Map<String, Optional<Proxy>> result = new LinkedHashMap<>();
        if (values != null) {
            UnaryOperator<String> resolver = valueResolver != null ? valueResolver : UnaryOperator.identity();
            values.forEach((service, value) -> {
                if (service == null || service.isBlank()) {
                    throw new IllegalArgumentException("Пустое имя сервиса в service-proxies. Доступны: " + knownList() + ".");
                }
                String name = service.trim().toLowerCase(Locale.ROOT);
                if (!KNOWN.contains(name)) {
                    throw new IllegalArgumentException("Неизвестный сервис '" + service + "' в service-proxies. Доступны: "
                        + knownList() + ".");
                }
                String resolved = resolver.apply(value != null ? value : "");
                result.put(name, parse(resolved));
            });
        }
        return result;
    }

    private boolean hasLoginProxy() {
        return proxy.map(Proxy::hasLogin).orElse(false)
            || serviceProxies.values().stream().anyMatch(p -> p.map(Proxy::hasLogin).orElse(false));
    }

    private static String knownList() {
        return String.join(", ", KNOWN.stream().sorted().toList());
    }

    /** Декодирует {@code %HH} как UTF-8, сохраняя {@code +} буквальным (в отличие от {@code URLDecoder}). */
    private static String decodePercent(String raw) {
        if (raw == null || raw.isEmpty() || raw.indexOf('%') < 0) {
            return raw == null ? "" : raw;
        }
        StringBuilder out = new StringBuilder(raw.length());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int i = 0;
        while (i < raw.length()) {
            char ch = raw.charAt(i);
            if (ch == '%' && i + 2 < raw.length()) {
                int hi = Character.digit(raw.charAt(i + 1), 16);
                int lo = Character.digit(raw.charAt(i + 2), 16);
                if (hi >= 0 && lo >= 0) {
                    bytes.write((hi << 4) | lo);
                    i += 3;
                    continue;
                }
            }
            if (bytes.size() > 0) {
                out.append(bytes.toString(StandardCharsets.UTF_8));
                bytes.reset();
            }
            out.append(ch);
            i++;
        }
        if (bytes.size() > 0) {
            out.append(bytes.toString(StandardCharsets.UTF_8));
        }
        return out.toString();
    }

    /**
     * Java по умолчанию запрещает Basic-логин/пароль к прокси для HTTPS-туннеля (схема {@code Basic} отключена).
     * Снимаем это ограничение с сохранением остальных схем, если они заданы.
     */
    public static void ensureProxyTunnelingAllowed() {
        String current = System.getProperty(TUNNEL_DISABLED_SCHEMES_PROP);
        if (current == null || current.isBlank()) {
            System.setProperty(TUNNEL_DISABLED_SCHEMES_PROP, "");
            return;
        }
        List<String> kept = Arrays.stream(current.split(","))
            .map(String::trim)
            .filter(item -> !item.isEmpty() && !"basic".equalsIgnoreCase(item))
            .toList();
        System.setProperty(TUNNEL_DISABLED_SCHEMES_PROP, String.join(",", kept));
    }
}
