package fr.limbbylimb.config;

import com.mojang.logging.LogUtils;
import fr.limbbylimb.LimbByLimb;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * One small settings file of the mod, {@code config/<name>.properties}: written with its defaults and
 * their documentation the first time it is read, read again whenever it changes on disk (looked at no
 * more than once a second), so an edit applies without restarting. A missing or malformed value keeps
 * its default (logged); a setting the file does not have yet is added at its end. Each side has its
 * own file ({@code client.ClientConfig}, {@code server.ServerConfig}); an instance is used from one thread only.
 */
public final class ConfigFile {

    private static final Logger LOG = LogUtils.getLogger();
    private static final long CHECK_INTERVAL_MILLIS = 1000;

    private final String fileName;
    private final String description;
    private final Map<String, Setting> settings = new LinkedHashMap<>();
    private final Properties values = new Properties();
    private long lastCheck;
    private long lastModified = Long.MIN_VALUE;

    private record Setting(String defaultValue, String documentation) {}

    /** @param description the file's first comment line: what it is */
    public ConfigFile(String name, String description) {
        this.fileName = name + ".properties";
        this.description = description;
    }

    /** Declares a setting, its default and one line saying what it does and what it takes. */
    public ConfigFile define(String key, String defaultValue, String documentation) {
        settings.put(key, new Setting(defaultValue, documentation));
        return this;
    }

    public boolean getBoolean(String key) {
        String value = get(key).trim().toLowerCase(Locale.ROOT);
        if (value.equals("true") || value.equals("false")) return value.equals("true");
        return invalid(key, value).equals("true");
    }

    public int getInt(String key, int min, int max) {
        String value = get(key).trim();
        try {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) return number;
        } catch (NumberFormatException ignored) {
            // Falls back to the default below.
        }
        return Integer.parseInt(invalid(key, value + " (from " + min + " to " + max + ")"));
    }

    private String get(String key) {
        refresh();
        return values.getProperty(key, settings.get(key).defaultValue());
    }

    private String invalid(String key, String value) {
        String fallback = settings.get(key).defaultValue();
        LOG.warn("Invalid value {} for {} in {}, using {}", value, key, fileName, fallback);
        values.setProperty(key, fallback);
        return fallback;
    }

    private void refresh() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < CHECK_INTERVAL_MILLIS) return;
        lastCheck = now;
        Path file = LimbByLimb.configDirectory().resolve(fileName);
        try {
            if (!Files.exists(file)) writeDefaults(file);
            long modified = Files.getLastModifiedTime(file).toMillis();
            if (modified == lastModified) return;
            lastModified = modified;
            values.clear();
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                values.load(reader);
            }
            appendMissing(file);
            LOG.info("Read {}", file);
        } catch (IOException e) {
            LOG.warn("Could not read {}, using the defaults", file, e);
        }
    }

    /** Settings added since the file was written go at its end, with their defaults and documentation. */
    private void appendMissing(Path file) throws IOException {
        StringBuilder missing = new StringBuilder();
        for (Map.Entry<String, Setting> entry : settings.entrySet()) {
            if (!values.containsKey(entry.getKey())) missing.append(entry(entry.getKey(), entry.getValue()));
        }
        if (missing.isEmpty()) return;
        Files.writeString(file, missing, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        lastModified = Files.getLastModifiedTime(file).toMillis();
    }

    private static String entry(String key, Setting setting) {
        return "\n# " + setting.documentation() + "\n" + key + "=" + setting.defaultValue() + "\n";
    }

    private void writeDefaults(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("# " + description + "\n");
            writer.write("# Edits apply within a second, without restarting.\n");
            for (Map.Entry<String, Setting> entry : settings.entrySet()) writer.write(entry(entry.getKey(), entry.getValue()));
        }
    }
}
