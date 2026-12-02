package ru.privatenull.pnauth.config;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Разрешает секреты только из явной конструкции ${ENV:NAME}; произвольные подстановки запрещены. */
public final class SecretResolver {
    private static final Pattern PATTERN = Pattern.compile("^\\$\\{ENV:([A-Z][A-Z0-9_]*)}$");

    private SecretResolver() {
    }

    public static String resolve(String value) {
        return resolve(value, System.getenv());
    }

    public static String resolve(String value, Map<String, String> environment) {
        String source = value == null ? "" : value.trim();
        Matcher matcher = PATTERN.matcher(source);
        if (!matcher.matches()) {
            return source;
        }
        String name = matcher.group(1);
        String resolved = environment.get(name);
        if (resolved == null) {
            throw new IllegalArgumentException("Environment variable " + name + " is not set");
        }
        return resolved;
    }
}
