package cn.drcomo.vtp.config;

import cn.drcomo.vtp.DrcomoVTP;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Language/message manager for DrcomoVTP
 * Uses MiniMessage format for rich text support
 */
public class LangManager {

    private final DrcomoVTP plugin;
    private final Path dataDirectory;
    private final Path langFile;
    private final MiniMessage miniMessage;

    private Map<String, Object> messages;
    private String prefix;

    public LangManager(DrcomoVTP plugin, Path dataDirectory) {
        this.plugin = plugin;
        this.dataDirectory = dataDirectory;
        this.langFile = dataDirectory.resolve("lang.yml");
        this.miniMessage = MiniMessage.miniMessage();
    }

    /**
     * Load language file
     * @return true if successful
     */
    public boolean load() {
        try {
            // Create data directory if it doesn't exist
            if (!Files.exists(dataDirectory)) {
                Files.createDirectories(dataDirectory);
            }

            // Copy default lang if it doesn't exist
            if (!Files.exists(langFile)) {
                saveDefaultLang();
            }

            // Load messages
            Yaml yaml = new Yaml();
            try (InputStream is = Files.newInputStream(langFile)) {
                messages = yaml.load(is);
            }

            // Load prefix
            this.prefix = getString("prefix", "<gradient:#00d4ff:#00ff88>[VTP]</gradient> ");

            plugin.getLogger().info("Language configuration loaded successfully.");
            return true;

        } catch (Exception e) {
            plugin.getLogger().error("Failed to load language configuration", e);
            return false;
        }
    }

    private void saveDefaultLang() throws IOException {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("lang.yml")) {
            if (is == null) {
                throw new IOException("Default lang.yml not found in resources");
            }
            try (OutputStream os = Files.newOutputStream(langFile)) {
                is.transferTo(os);
            }
        }
    }

    /**
     * Get a raw string message by path
     * @param path dot-separated path (e.g., "command.no_permission")
     * @param defaultValue fallback value
     * @return the message string
     */
    @SuppressWarnings("unchecked")
    public String getString(String path, String defaultValue) {
        String[] parts = path.split("\\.");
        Object current = messages;

        for (String part : parts) {
            if (current instanceof Map) {
                current = ((Map<String, Object>) current).get(part);
            } else {
                return defaultValue;
            }
        }

        return current != null ? current.toString() : defaultValue;
    }

    /**
     * Get a component message with prefix
     * @param path message path
     * @param args placeholder arguments (pairs of name, value)
     * @return formatted component
     */
    public Component get(String path, Object... args) {
        String raw = getString(path, "<red>Missing message: " + path + "</red>");
        return parse(prefix + raw, args);
    }

    /**
     * Get a component message without prefix
     * @param path message path
     * @param args placeholder arguments (pairs of name, value)
     * @return formatted component
     */
    public Component getRaw(String path, Object... args) {
        String raw = getString(path, "<red>Missing message: " + path + "</red>");
        return parse(raw, args);
    }

    /**
     * Parse a MiniMessage string with placeholders
     * Supports both indexed {0}, {1} and named placeholders
     * @param message the message to parse
     * @param args placeholder values
     * @return parsed component
     */
    private Component parse(String message, Object... args) {
        // Replace indexed placeholders {0}, {1}, etc.
        for (int i = 0; i < args.length; i++) {
            message = message.replace("{" + i + "}", String.valueOf(args[i]));
        }

        // Build tag resolvers for any named placeholders
        TagResolver.Builder builder = TagResolver.builder();
        for (int i = 0; i + 1 < args.length; i += 2) {
            if (args[i] instanceof String name) {
                String value = String.valueOf(args[i + 1]);
                builder.resolver(Placeholder.unparsed(name, value));
            }
        }

        return miniMessage.deserialize(message, builder.build());
    }

    /**
     * Get the prefix component
     * @return prefix component
     */
    public Component getPrefix() {
        return miniMessage.deserialize(prefix);
    }

    /**
     * Get reason code message
     * @param reasonCode the reason code byte
     * @return human-readable reason string
     */
    public String getReasonMessage(byte reasonCode) {
        return switch (reasonCode) {
            case 0 -> getString("reason.ok", "Success");
            case 1 -> getString("reason.offline", "Target player is offline");
            case 2 -> getString("reason.server_down", "Target server is unavailable");
            case 3 -> getString("reason.timeout", "Request timed out");
            case 4 -> getString("reason.no_permission", "Permission denied");
            case 5 -> getString("reason.world_blocked", "Target world is restricted");
            case 6 -> getString("reason.unsafe_location", "Target location is unsafe");
            case 7 -> getString("reason.bridge_not_ready", "Bridge plugin is not ready");
            case 8 -> getString("reason.internal_error", "Internal error occurred");
            default -> getString("reason.unknown", "Unknown error");
        };
    }
}
