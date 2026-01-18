package cn.drcomo.vtpbridge;

import cn.drcomo.corelib.async.AsyncTaskManager;
import cn.drcomo.corelib.config.YamlUtil;
import cn.drcomo.corelib.hook.placeholder.PlaceholderAPIUtil;
import cn.drcomo.corelib.message.MessageService;
import cn.drcomo.corelib.util.DebugUtil;
import cn.drcomo.vtpbridge.audit.AuditSink;
import cn.drcomo.vtpbridge.config.BridgeConfigManager;
import cn.drcomo.vtpbridge.messaging.ProxyMessageListener;
import cn.drcomo.vtpbridge.placeholder.PlaceholderProvider;
import cn.drcomo.vtpbridge.protocol.HmacSigner;
import cn.drcomo.vtpbridge.protocol.ReplayProtector;
import cn.drcomo.vtpbridge.teleport.RestrictionService;
import cn.drcomo.vtpbridge.teleport.SafeTeleportService;
import cn.drcomo.vtpbridge.teleport.TeleportExecutor;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * DrcomoVTPBridge - Bukkit 端跨服传送桥接插件主类
 * <p>
 * 职责:
 * <ul>
 *   <li>接收并验证来自 Velocity 的 Plugin Message</li>
 *   <li>执行实际的 teleport 操作</li>
 *   <li>计算安全落点</li>
 *   <li>返回结果回执</li>
 * </ul>
 */
public class DrcomoVTPBridge extends JavaPlugin {

    /** Plugin Message 通道标识 */
    public static final String CHANNEL_ID = "drcomo:vtp";

    private static DrcomoVTPBridge instance;

    // DrcomoCoreLib 核心组件
    private DebugUtil logger;
    private YamlUtil yamlUtil;
    private AsyncTaskManager asyncManager;
    private PlaceholderAPIUtil placeholderAPIUtil;
    private MessageService messageService;

    // 本插件服务组件
    private BridgeConfigManager configManager;
    private HmacSigner hmacSigner;
    private ReplayProtector replayProtector;
    private RestrictionService restrictionService;
    private SafeTeleportService safeTeleportService;
    private TeleportExecutor teleportExecutor;
    private AuditSink auditSink;
    private PlaceholderProvider placeholderProvider;
    private ProxyMessageListener messageListener;

    @Override
    public void onEnable() {
        instance = this;

        // 初始化 DrcomoCoreLib 核心组件
        initCoreLibComponents();

        // 初始化本插件组件
        initBridgeComponents();

        // 注册 Plugin Message 通道
        registerChannels();

        logger.info("DrcomoVTPBridge 已启用 (v" + getDescription().getVersion() + ")");
    }

    @Override
    public void onDisable() {
        // 关闭异步任务管理器
        if (asyncManager != null) {
            asyncManager.close();
        }

        // 关闭审计日志
        if (auditSink != null) {
            auditSink.close();
        }

        // 关闭 YamlUtil (文件监听等)
        if (yamlUtil != null) {
            yamlUtil.saveAllDirtyConfigs();
            yamlUtil.close();
        }

        // 注销通道
        unregisterChannels();

        logger.info("DrcomoVTPBridge 已禁用");
        instance = null;
    }

    /**
     * 初始化 DrcomoCoreLib 核心组件
     */
    private void initCoreLibComponents() {
        // 日志工具 - 默认 INFO 级别，后续由配置覆盖
        logger = new DebugUtil(this, DebugUtil.LogLevel.INFO);

        // 配置管理工具
        yamlUtil = new YamlUtil(this, logger);

        // 加载配置
        yamlUtil.loadConfig("config");
        yamlUtil.loadConfig("lang");

        // 根据配置设置日志级别
        String logLevel = yamlUtil.getString("config", "debug.level", "INFO");
        logger.setLevel(DebugUtil.LogLevel.fromString(logLevel, DebugUtil.LogLevel.INFO));

        // 异步任务管理器
        asyncManager = new AsyncTaskManager(this, logger);

        // PlaceholderAPI 工具
        placeholderAPIUtil = new PlaceholderAPIUtil(this, "drcomovtp");

        // 消息服务
        messageService = new MessageService(
                this,
                logger,
                yamlUtil,
                placeholderAPIUtil,
                "lang",
                "messages."
        );
    }

    /**
     * 初始化本插件业务组件
     */
    private void initBridgeComponents() {
        // 配置管理器
        configManager = new BridgeConfigManager(yamlUtil, logger);

        // HMAC 签名器
        hmacSigner = new HmacSigner(configManager.getHmacSecretBytes(), logger);

        // 重放保护器
        replayProtector = new ReplayProtector(
                configManager.getNonceCacheSize(),
                configManager.getTimestampWindowMs(),
                logger
        );

        // 世界限制服务
        restrictionService = new RestrictionService(configManager, logger);

        // 安全传送服务
        safeTeleportService = new SafeTeleportService(configManager, logger);

        // 审计日志
        auditSink = new AuditSink(this, configManager, asyncManager, logger);

        // 传送执行器
        teleportExecutor = new TeleportExecutor(
                this,
                safeTeleportService,
                restrictionService,
                auditSink,
                logger
        );

        // 占位符提供器 (可选)
        if (configManager.isPlaceholdersEnabled()) {
            placeholderProvider = new PlaceholderProvider(this, configManager, logger);
            placeholderProvider.registerExpansion();
        }

        // 消息监听器
        messageListener = new ProxyMessageListener(
                this,
                hmacSigner,
                replayProtector,
                teleportExecutor,
                auditSink,
                logger
        );
    }

    /**
     * 注册 Plugin Message 通道
     */
    private void registerChannels() {
        getServer().getMessenger().registerIncomingPluginChannel(this, CHANNEL_ID, messageListener);
        getServer().getMessenger().registerOutgoingPluginChannel(this, CHANNEL_ID);
        logger.info("已注册 Plugin Message 通道: " + CHANNEL_ID);
    }

    /**
     * 注销 Plugin Message 通道
     */
    private void unregisterChannels() {
        getServer().getMessenger().unregisterIncomingPluginChannel(this, CHANNEL_ID);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, CHANNEL_ID);
        logger.debug("已注销 Plugin Message 通道: " + CHANNEL_ID);
    }

    // ==================== Getter 方法 ====================

    public static DrcomoVTPBridge getInstance() {
        return instance;
    }

    public DebugUtil getDebugLogger() {
        return logger;
    }

    public YamlUtil getYamlUtil() {
        return yamlUtil;
    }

    public AsyncTaskManager getAsyncManager() {
        return asyncManager;
    }

    public MessageService getMessageService() {
        return messageService;
    }

    public BridgeConfigManager getConfigManager() {
        return configManager;
    }

    public HmacSigner getHmacSigner() {
        return hmacSigner;
    }

    public ReplayProtector getReplayProtector() {
        return replayProtector;
    }

    public TeleportExecutor getTeleportExecutor() {
        return teleportExecutor;
    }

    public AuditSink getAuditSink() {
        return auditSink;
    }
}
