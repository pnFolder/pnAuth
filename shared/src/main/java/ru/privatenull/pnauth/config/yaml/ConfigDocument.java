package ru.privatenull.pnauth.config.yaml;

import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.loader.ConfigurationLoader;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Java-friendly boundary around Configurate; auth-core receives snapshots, not YAML nodes. */
public final class ConfigDocument {
    private final Path path;
    private final ConfigurationLoader<? extends ConfigurationNode> loader;
    private final ConfigurationNode node;

    private ConfigDocument(Path path, ConfigurationLoader<? extends ConfigurationNode> loader, ConfigurationNode node) {
        this.path = path;
        this.loader = loader;
        this.node = node;
    }

    public ConfigurationNode node() {
        return node;
    }

    public ConfigurationNode getNode() {
        return node;
    }

    /** Writes directly to the configured file. Prefer {@link #saveAtomically()} for persistent settings. */
    public void save() throws IOException {
        loader.save(node);
    }

    /**
     * Persists a complete YAML document through a sibling temporary file and a replace move.
     * A failed process cannot leave a partially-written configuration at {@code path}.
     */
    public void saveAtomically() throws IOException {
        Path parent = path.getParent();
        if (parent == null) {
            throw new IllegalStateException("Configuration file must have a parent directory: " + path);
        }
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "." + path.getFileName(), ".tmp");
        try {
            YamlConfigurationLoader.builder().path(temporary).build().save(node);
            moveReplacing(temporary, path);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Creates a recoverable byte-for-byte backup before a schema migration. */
    public Path backup() throws IOException {
        return backup(".bak");
    }

    /** Creates a recoverable byte-for-byte backup before a schema migration. */
    public Path backup(String suffix) throws IOException {
        if (suffix == null || suffix.isBlank()) {
            throw new IllegalArgumentException("Backup suffix must not be blank");
        }
        Path parent = path.getParent();
        if (parent == null) {
            throw new IllegalStateException("Configuration file must have a parent directory: " + path);
        }
        Files.createDirectories(parent);
        Path backup = path.resolveSibling(path.getFileName().toString() + suffix);
        Path temporary = Files.createTempFile(parent, "." + path.getFileName(), ".backup.tmp");
        try {
            Files.copy(path, temporary, StandardCopyOption.REPLACE_EXISTING);
            moveReplacing(temporary, backup);
        } finally {
            Files.deleteIfExists(temporary);
        }
        return backup;
    }

    public static ConfigDocument open(Path path) throws IOException {
        Path normalized = path.toAbsolutePath().normalize();
        YamlConfigurationLoader loader = YamlConfigurationLoader.builder().path(normalized).build();
        return new ConfigDocument(normalized, loader, loader.load());
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
