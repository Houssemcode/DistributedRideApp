package common;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Lightweight zero-dependency loader for {@code .env} configuration files.
 * <p>
 * Lookup precedence: OS environment variable &gt; {@code .env} file &gt; built-in default.
 * An alternate file path can be passed via {@code -Denv.file=path/to/file}.
 */
public final class EnvConfig {
    private static final String DEFAULT_ENV_FILE = ".env";
    private static final Map<String, String> FILE_VALUES = loadEnvFile();

    private EnvConfig() {
    }

    private static Map<String, String> loadEnvFile() {
        String configuredPath = System.getProperty("env.file", DEFAULT_ENV_FILE);
        Path path = Path.of(configuredPath);
        if (!Files.isRegularFile(path)) {
            return Collections.emptyMap();
        }

        Map<String, String> values = new HashMap<>();
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (trimmed.startsWith("export ")) {
                    trimmed = trimmed.substring("export ".length()).trim();
                }
                int eq = trimmed.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = trimmed.substring(0, eq).trim();
                String value = stripQuotes(trimmed.substring(eq + 1).trim());
                if (!key.isEmpty()) {
                    values.put(key, value);
                }
            }
        } catch (IOException e) {
            System.err.println("[EnvConfig] Warning: could not read " + path + ": " + e.getMessage());
        }
        return Collections.unmodifiableMap(values);
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }

    /**
     * Returns the value for {@code key} using precedence: OS env &gt; {@code .env} &gt; {@code defaultValue}.
     */
    public static String get(String key, String defaultValue) {
        String sysVal = System.getenv(key);
        if (sysVal != null && !sysVal.isBlank()) {
            return sysVal.trim();
        }
        String fileVal = FILE_VALUES.get(key);
        if (fileVal != null && !fileVal.isBlank()) {
            return fileVal.trim();
        }
        return defaultValue;
    }

    /**
     * Returns the integer value for {@code key}, falling back to {@code defaultValue} if unset.
     */
    public static int getInt(String key, int defaultValue) {
        String raw = get(key, null);
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Invalid integer for config key '" + key + "': " + raw, e);
        }
    }

    /**
     * Sets {@code java.rmi.server.hostname} from {@code hostKey} when not already supplied via {@code -D},
     * provided the configured host is a non-loopback address.
     */
    public static void applyRmiHostnameIfConfigured(String hostKey) {
        String existing = System.getProperty("java.rmi.server.hostname");
        if (existing != null && !existing.isBlank()) {
            return;
        }
        String host = get(hostKey, null);
        if (host != null && !host.equalsIgnoreCase("localhost") && !host.equals("127.0.0.1")) {
            System.setProperty("java.rmi.server.hostname", host);
        }
    }
}
