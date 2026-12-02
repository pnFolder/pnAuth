package ru.privatenull.pnauth.config.yaml;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Centralized safe SnakeYAML configuration.
 *
 * We only need plain YAML primitives for configuration/messages:
 * Maps, Lists, Strings, Numbers, Booleans and nulls.
 *
 * Using SnakeYAML default constructors may allow instantiating arbitrary Java types
 * via YAML tags, which is unsafe when files can be modified by third parties.
 */
public final class SafeYaml {
    private SafeYaml() {
    }

    public static Yaml create() {
        LoaderOptions options = new LoaderOptions();
        // harden parsing to avoid "billion laughs" style memory abuse
        options.setMaxAliasesForCollections(50);
        options.setCodePointLimit(2_000_000);
        // SnakeYAML 2.x exposes this via a setter.
        options.setAllowDuplicateKeys(false);
        return new Yaml(new SafeConstructor(options));
    }
}
