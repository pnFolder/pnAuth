package ru.privatenull.pnauth.config.settings;

import ru.privatenull.pnauth.security.password.HashAlgorithm;

import java.time.Duration;
import java.util.regex.Pattern;

public record AuthSettings(
    int minPasswordLength,
    int maxPasswordLength,
    int maxLoginAttempts,
    Duration lockoutDuration,
    String usernamePattern,
    HashSettings hashing,
    PasswordRules passwordRules,
    RejoinSettings rejoin,
    NameRules names
) {
    /**
     * Проверки ника при входе.
     *
     * @param checkOnJoin  не пускать на сервер ник, который не подходит под шаблон (иначе только отказ в /register)
     * @param originalCase пускать только с ником в том же регистре, что при регистрации (Steve, а не steve)
     */
    public record NameRules(boolean checkOnJoin, boolean originalCase) {
        public static final NameRules OFF = new NameRules(false, false);
    }

    public AuthSettings(
        int minPasswordLength,
        int maxPasswordLength,
        int maxLoginAttempts,
        Duration lockoutDuration,
        String usernamePattern,
        HashSettings hashing,
        PasswordRules passwordRules,
        RejoinSettings rejoin
    ) {
        this(minPasswordLength, maxPasswordLength, maxLoginAttempts, lockoutDuration, usernamePattern, hashing, passwordRules,
            rejoin, NameRules.OFF);
    }

    public AuthSettings(
        int minPasswordLength,
        int maxPasswordLength,
        int maxLoginAttempts,
        Duration lockoutDuration,
        String usernamePattern,
        HashSettings hashing,
        PasswordRules passwordRules
    ) {
        this(minPasswordLength, maxPasswordLength, maxLoginAttempts, lockoutDuration, usernamePattern, hashing, passwordRules,
            RejoinSettings.OFF);
    }

    public AuthSettings(
        int minPasswordLength,
        int maxPasswordLength,
        int maxLoginAttempts,
        Duration lockoutDuration,
        String usernamePattern,
        HashSettings hashing
    ) {
        this(minPasswordLength, maxPasswordLength, maxLoginAttempts, lockoutDuration, usernamePattern, hashing,
            PasswordRules.OFF);
    }

    public AuthSettings {
        passwordRules = passwordRules == null ? PasswordRules.OFF : passwordRules;
        rejoin = rejoin == null ? RejoinSettings.OFF : rejoin;
        names = names == null ? NameRules.OFF : names;
        if (minPasswordLength < 1) {
            throw new IllegalArgumentException("minPasswordLength must be positive");
        }
        if (maxPasswordLength < minPasswordLength) {
            throw new IllegalArgumentException("maxPasswordLength must not be smaller than minPasswordLength");
        }
        if (maxLoginAttempts < 1) {
            throw new IllegalArgumentException("maxLoginAttempts must be positive");
        }
        if (lockoutDuration == null || lockoutDuration.isNegative() || lockoutDuration.isZero()) {
            throw new IllegalArgumentException("lockoutDuration must be positive");
        }
        if (usernamePattern == null || usernamePattern.isBlank()) {
            throw new IllegalArgumentException("usernamePattern must not be blank");
        }
        if (hashing == null) {
            throw new IllegalArgumentException("hashing must not be null");
        }
        try {
            Pattern.compile(usernamePattern);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("usernamePattern is invalid", exception);
        }
    }

    public AuthSettings(
        int minPasswordLength,
        int maxPasswordLength,
        int maxLoginAttempts,
        Duration lockoutDuration,
        int hashIterations
    ) {
        this(
            minPasswordLength,
            maxPasswordLength,
            maxLoginAttempts,
            lockoutDuration,
            "^[A-Za-z0-9_]{3,16}$",
            new HashSettings(HashAlgorithm.PBKDF2, hashIterations, 12, 2, 65_536, 1)
        );
    }

    public AuthSettings(
        int minPasswordLength,
        int maxPasswordLength,
        int maxLoginAttempts,
        Duration lockoutDuration,
        int hashIterations,
        String usernamePattern,
        HashAlgorithm hashAlgorithm,
        int bcryptCost,
        int argon2Iterations,
        int argon2Memory,
        int argon2Parallelism
    ) {
        this(minPasswordLength, maxPasswordLength, maxLoginAttempts, lockoutDuration, hashIterations, usernamePattern,
            hashAlgorithm, bcryptCost, argon2Iterations, argon2Memory, argon2Parallelism, PasswordRules.OFF);
    }

    public AuthSettings(
        int minPasswordLength,
        int maxPasswordLength,
        int maxLoginAttempts,
        Duration lockoutDuration,
        int hashIterations,
        String usernamePattern,
        HashAlgorithm hashAlgorithm,
        int bcryptCost,
        int argon2Iterations,
        int argon2Memory,
        int argon2Parallelism,
        PasswordRules passwordRules
    ) {
        this(
            minPasswordLength,
            maxPasswordLength,
            maxLoginAttempts,
            lockoutDuration,
            usernamePattern,
            new HashSettings(hashAlgorithm, hashIterations, bcryptCost, argon2Iterations, argon2Memory, argon2Parallelism),
            passwordRules
        );
    }

    public AuthSettings withRejoin(RejoinSettings settings) {
        return new AuthSettings(minPasswordLength, maxPasswordLength, maxLoginAttempts, lockoutDuration, usernamePattern,
            hashing, passwordRules, settings, names);
    }

    public AuthSettings withNames(NameRules rules) {
        return new AuthSettings(minPasswordLength, maxPasswordLength, maxLoginAttempts, lockoutDuration, usernamePattern,
            hashing, passwordRules, rejoin, rules);
    }

    public int hashIterations() {
        return hashing.pbkdf2Iterations();
    }

    public HashAlgorithm hashAlgorithm() {
        return hashing.algorithm();
    }

    public int bcryptCost() {
        return hashing.bcryptCost();
    }

    public int argon2Iterations() {
        return hashing.argon2Iterations();
    }

    public int argon2Memory() {
        return hashing.argon2Memory();
    }

    public int argon2Parallelism() {
        return hashing.argon2Parallelism();
    }

    public boolean isPasswordValid(String password) {
        return password != null && password.length() >= minPasswordLength && password.length() <= maxPasswordLength;
    }

    public boolean isUsernameValid(String username) {
        return username != null && Pattern.compile(usernamePattern).matcher(username).matches();
    }

    public static AuthSettings defaults() {
        return new AuthSettings(
            8,
            64,
            5,
            Duration.ofSeconds(60),
            "^[A-Za-z0-9_]{3,16}$",
            HashSettings.defaults()
        );
    }
}
