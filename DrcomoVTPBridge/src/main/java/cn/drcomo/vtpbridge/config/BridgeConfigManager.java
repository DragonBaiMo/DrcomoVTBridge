package cn.drcomo.vtpbridge.config;

import cn.drcomo.corelib.config.YamlUtil;
import cn.drcomo.corelib.util.DebugUtil;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * DrcomoVTPBridge 配置管理器
 * <p>
 * 封装对 config.yml 的读取，提供类型安全的访问方法。
 */
public class BridgeConfigManager {

    private final YamlUtil yamlUtil;
    private final DebugUtil logger;

    private static final String CONFIG_FILE = "config";

    // 缓存配置值
    private byte[] hmacSecretBytes;
    private long timestampWindowMs;
    private int nonceCacheSize;
    private boolean safeTeleportEnabled;
    private int safeTeleportRadius;
    private int safeTeleportMaxRadius;
    private String safeTeleportStrategy;
    private Set<String> blockedWorlds;
    private boolean blockedRegionsEnabled;
    private boolean auditEnabled;
    private String auditFilePath;
    private boolean placeholdersEnabled;
    private String placeholderExpansionId;
    private String placeholderStateKey;
    private String placeholderLastResultKey;
    private String placeholderLastTargetKey;

    public BridgeConfigManager(YamlUtil yamlUtil, DebugUtil logger) {
        this.yamlUtil = yamlUtil;
        this.logger = logger;
        loadConfig();
    }

    /**
     * 加载并解析配置
     */
    public void loadConfig() {
        logger.debug("加载 BridgeConfigManager 配置...");

        // 安全配置
        String secretHex = yamlUtil.getString(CONFIG_FILE, "security.hmac_secret_hex",
                "0000000000000000000000000000000000000000000000000000000000000000");
        hmacSecretBytes = hexStringToBytes(secretHex);
        if (hmacSecretBytes.length != 32) {
            logger.error("HMAC Secret 必须为 64 个十六进制字符 (32 字节)，当前长度: " + secretHex.length());
            hmacSecretBytes = new byte[32]; // 使用空密钥作为回退
        }

        timestampWindowMs = yamlUtil.getLong(CONFIG_FILE, "security.timestamp_window_ms", 10000L);
        nonceCacheSize = yamlUtil.getInt(CONFIG_FILE, "security.nonce_cache_size", 5000);

        // 安全传送配置
        safeTeleportEnabled = yamlUtil.getBoolean(CONFIG_FILE, "safe_teleport.enabled", true);
        safeTeleportRadius = yamlUtil.getInt(CONFIG_FILE, "safe_teleport.radius", 2);
        safeTeleportMaxRadius = yamlUtil.getInt(CONFIG_FILE, "safe_teleport.max_radius", 6);
        safeTeleportStrategy = yamlUtil.getString(CONFIG_FILE, "safe_teleport.strategy", "NEAR_TARGET");

        // 世界限制配置
        List<String> blockedWorldList = yamlUtil.getStringList(CONFIG_FILE, "restrictions.blocked_worlds",
                List.of());  // 默认不限制任何世界
        blockedWorlds = new HashSet<>();
        for (String world : blockedWorldList) {
            blockedWorlds.add(world.toLowerCase());
        }
        blockedRegionsEnabled = yamlUtil.getBoolean(CONFIG_FILE, "restrictions.blocked_regions_enabled", false);

        logger.info("加载世界限制列表: " + blockedWorlds);

        // 审计配置
        auditEnabled = yamlUtil.getBoolean(CONFIG_FILE, "audit.enabled", true);
        auditFilePath = yamlUtil.getString(CONFIG_FILE, "audit.file", "logs/drcomovtp_audit.log");

        // 占位符配置
        placeholdersEnabled = yamlUtil.getBoolean(CONFIG_FILE, "placeholders.enabled", true);
        placeholderExpansionId = yamlUtil.getString(CONFIG_FILE, "placeholders.expansion_id", "drcomovtp");
        placeholderStateKey = yamlUtil.getString(CONFIG_FILE, "placeholders.state_key", "state");
        placeholderLastResultKey = yamlUtil.getString(CONFIG_FILE, "placeholders.last_result_key", "last_result");
        placeholderLastTargetKey = yamlUtil.getString(CONFIG_FILE, "placeholders.last_target_key", "last_target");

        logger.info("配置加载完成 - 时间窗口: " + timestampWindowMs + "ms, Nonce缓存: " + nonceCacheSize);
    }

    /**
     * 重新加载配置
     */
    public void reloadConfig() {
        yamlUtil.reloadConfig(CONFIG_FILE);
        loadConfig();
        logger.info("配置已重新加载");
    }

    /**
     * 将十六进制字符串转换为字节数组
     */
    private byte[] hexStringToBytes(String hex) {
        if (hex == null || hex.isEmpty()) {
            return new byte[0];
        }
        // 移除可能的空格或分隔符
        hex = hex.replaceAll("[\\s-]", "");
        if (hex.length() % 2 != 0) {
            logger.warn("十六进制字符串长度必须为偶数");
            return new byte[0];
        }
        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            int index = i * 2;
            try {
                bytes[i] = (byte) Integer.parseInt(hex.substring(index, index + 2), 16);
            } catch (NumberFormatException e) {
                logger.error("无法解析十六进制字符串: " + hex.substring(index, index + 2));
                return new byte[0];
            }
        }
        return bytes;
    }

    // ==================== Getter 方法 ====================

    public byte[] getHmacSecretBytes() {
        return hmacSecretBytes;
    }

    public long getTimestampWindowMs() {
        return timestampWindowMs;
    }

    public int getNonceCacheSize() {
        return nonceCacheSize;
    }

    public boolean isSafeTeleportEnabled() {
        return safeTeleportEnabled;
    }

    public int getSafeTeleportRadius() {
        return safeTeleportRadius;
    }

    public int getSafeTeleportMaxRadius() {
        return safeTeleportMaxRadius;
    }

    public String getSafeTeleportStrategy() {
        return safeTeleportStrategy;
    }

    public Set<String> getBlockedWorlds() {
        return blockedWorlds;
    }

    public boolean isBlockedRegionsEnabled() {
        return blockedRegionsEnabled;
    }

    public boolean isAuditEnabled() {
        return auditEnabled;
    }

    public String getAuditFilePath() {
        return auditFilePath;
    }

    public boolean isPlaceholdersEnabled() {
        return placeholdersEnabled;
    }

    public String getPlaceholderExpansionId() {
        return placeholderExpansionId;
    }

    public String getPlaceholderStateKey() {
        return placeholderStateKey;
    }

    public String getPlaceholderLastResultKey() {
        return placeholderLastResultKey;
    }

    public String getPlaceholderLastTargetKey() {
        return placeholderLastTargetKey;
    }
}
