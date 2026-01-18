package cn.drcomo.vtp.config;

import cn.drcomo.vtp.DrcomoVTP;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Configuration manager for DrcomoVTP
 * Handles loading and accessing plugin configuration values
 */
public class ConfigManager {

    private final DrcomoVTP plugin;
    private final Path dataDirectory;
    private final Path configFile;

    private Map<String, Object> config;

    // Cached values
    private String pluginId;
    private String channel;
    private String debugLevel;

    // Permissions
    private String permissionBase;
    private String permissionTp;
    private String permissionHere;
    private String permissionWhere;
    private String permissionReload;
    private String permissionDebug;

    // Timeouts
    private long connectTimeoutMs;
    private long tpTimeoutMs;

    // Fallback
    private String fallbackServer;
    private boolean onFailReturnOrigin;

    // Security
    private byte[] hmacSecret;
    private long timestampWindowMs;
    private int nonceCacheSize;

    // Features
    private boolean whereReturnExactLocation;
    private boolean auditEnabled;
    private boolean cancelPreviousOnNewRequest;

    // Restrictions
    private List<String> allowedServers;
    private List<String> denyTargetsWithPermission;

    public ConfigManager(DrcomoVTP plugin, Path dataDirectory) {
        this.plugin = plugin;
        this.dataDirectory = dataDirectory;
        this.configFile = dataDirectory.resolve("config.yml");
    }

    /**
     * Load configuration from file
     * @return true if successful
     */
    public boolean load() {
        try {
            // Create data directory if it doesn't exist
            if (!Files.exists(dataDirectory)) {
                Files.createDirectories(dataDirectory);
            }

            // Copy default config if it doesn't exist
            if (!Files.exists(configFile)) {
                saveDefaultConfig();
            }

            // Load config
            Yaml yaml = new Yaml();
            try (InputStream is = Files.newInputStream(configFile)) {
                config = yaml.load(is);
            }

            // Parse values
            parseConfig();

            plugin.getLogger().info("Configuration loaded successfully.");
            return true;

        } catch (Exception e) {
            plugin.getLogger().error("Failed to load configuration", e);
            return false;
        }
    }

    private void saveDefaultConfig() throws IOException {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("config.yml")) {
            if (is == null) {
                throw new IOException("Default config.yml not found in resources");
            }
            try (OutputStream os = Files.newOutputStream(configFile)) {
                is.transferTo(os);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void parseConfig() {
        // Plugin section
        Map<String, Object> pluginSection = getSection("plugin");
        this.pluginId = getString(pluginSection, "id", "drcomovtp");
        this.channel = getString(pluginSection, "channel", "drcomo:vtp");

        // Debug section
        Map<String, Object> debugSection = getSection("debug");
        this.debugLevel = getString(debugSection, "level", "INFO");

        // Permission section
        Map<String, Object> permSection = getSection("permission");
        this.permissionBase = getString(permSection, "base", "drcomovtp.admin");
        this.permissionTp = getString(permSection, "tp", "drcomovtp.tp");
        this.permissionHere = getString(permSection, "here", "drcomovtp.here");
        this.permissionWhere = getString(permSection, "where", "drcomovtp.where");
        this.permissionReload = getString(permSection, "reload", "drcomovtp.reload");
        this.permissionDebug = getString(permSection, "debug", "drcomovtp.debug");

        // Timeout section
        Map<String, Object> timeoutSection = getSection("timeout");
        this.connectTimeoutMs = getLong(timeoutSection, "connect_ms", 5000L);
        this.tpTimeoutMs = getLong(timeoutSection, "tp_ms", 3000L);

        // Fallback section
        Map<String, Object> fallbackSection = getSection("fallback");
        this.fallbackServer = getString(fallbackSection, "server", "hub");
        this.onFailReturnOrigin = getBoolean(fallbackSection, "on_fail_return_origin", true);

        // Security section
        Map<String, Object> securitySection = getSection("security");
        String hmacHex = getString(securitySection, "hmac_secret_hex",
                "0000000000000000000000000000000000000000000000000000000000000000");
        this.hmacSecret = hexToBytes(hmacHex);
        this.timestampWindowMs = getLong(securitySection, "timestamp_window_ms", 10000L);
        this.nonceCacheSize = getInt(securitySection, "nonce_cache_size", 5000);

        // Features section
        Map<String, Object> featuresSection = getSection("features");
        this.whereReturnExactLocation = getBoolean(featuresSection, "where_return_exact_location", true);
        this.auditEnabled = getBoolean(featuresSection, "audit_enabled", true);
        this.cancelPreviousOnNewRequest = getBoolean(featuresSection, "cancel_previous_on_new_request", true);

        // Restrictions section
        Map<String, Object> restrictionsSection = getSection("restrictions");
        this.allowedServers = getStringList(restrictionsSection, "allowed_servers");
        this.denyTargetsWithPermission = getStringList(restrictionsSection, "deny_targets_with_permission");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getSection(String key) {
        Object value = config.get(key);
        if (value instanceof Map) {
            return (Map<String, Object>) value;
        }
        return Map.of();
    }

    private String getString(Map<String, Object> section, String key, String defaultValue) {
        Object value = section.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    private long getLong(Map<String, Object> section, String key, long defaultValue) {
        Object value = section.get(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return defaultValue;
    }

    private int getInt(Map<String, Object> section, String key, int defaultValue) {
        Object value = section.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return defaultValue;
    }

    private boolean getBoolean(Map<String, Object> section, String key, boolean defaultValue) {
        Object value = section.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return defaultValue;
    }

    @SuppressWarnings("unchecked")
    private List<String> getStringList(Map<String, Object> section, String key) {
        Object value = section.get(key);
        if (value instanceof List) {
            List<String> result = new ArrayList<>();
            for (Object item : (List<?>) value) {
                if (item != null) {
                    result.add(item.toString());
                }
            }
            return result;
        }
        return new ArrayList<>();
    }

    private byte[] hexToBytes(String hex) {
        if (hex == null || hex.length() != 64) {
            plugin.getLogger().warn("Invalid HMAC secret hex length. Using zeroed key.");
            return new byte[32];
        }
        byte[] bytes = new byte[32];
        for (int i = 0; i < 32; i++) {
            int index = i * 2;
            bytes[i] = (byte) Integer.parseInt(hex.substring(index, index + 2), 16);
        }
        return bytes;
    }

    // Getters

    public String getPluginId() {
        return pluginId;
    }

    public String getChannel() {
        return channel;
    }

    public String getDebugLevel() {
        return debugLevel;
    }

    public void setDebugLevel(String level) {
        this.debugLevel = level;
    }

    public String getPermissionBase() {
        return permissionBase;
    }

    public String getPermissionTp() {
        return permissionTp;
    }

    public String getPermissionHere() {
        return permissionHere;
    }

    public String getPermissionWhere() {
        return permissionWhere;
    }

    public String getPermissionReload() {
        return permissionReload;
    }

    public String getPermissionDebug() {
        return permissionDebug;
    }

    public long getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public long getTpTimeoutMs() {
        return tpTimeoutMs;
    }

    public String getFallbackServer() {
        return fallbackServer;
    }

    public boolean isOnFailReturnOrigin() {
        return onFailReturnOrigin;
    }

    public byte[] getHmacSecret() {
        return hmacSecret;
    }

    public long getTimestampWindowMs() {
        return timestampWindowMs;
    }

    public int getNonceCacheSize() {
        return nonceCacheSize;
    }

    public boolean isWhereReturnExactLocation() {
        return whereReturnExactLocation;
    }

    public boolean isAuditEnabled() {
        return auditEnabled;
    }

    public boolean isCancelPreviousOnNewRequest() {
        return cancelPreviousOnNewRequest;
    }

    public List<String> getAllowedServers() {
        return allowedServers;
    }

    public List<String> getDenyTargetsWithPermission() {
        return denyTargetsWithPermission;
    }

    /**
     * Check if a server is in the allowed list
     * @param serverName the server name to check
     * @return true if allowed (empty list means all allowed)
     */
    public boolean isServerAllowed(String serverName) {
        if (allowedServers == null || allowedServers.isEmpty()) {
            return true;
        }
        return allowedServers.contains(serverName);
    }
}
