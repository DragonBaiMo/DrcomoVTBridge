package cn.drcomo.vtp;

import cn.drcomo.vtp.audit.AuditService;
import cn.drcomo.vtp.command.VtpCommand;
import cn.drcomo.vtp.config.ConfigManager;
import cn.drcomo.vtp.config.LangManager;
import cn.drcomo.vtp.messaging.BridgeMessagingService;
import cn.drcomo.vtp.protocol.ReplayProtector;
import cn.drcomo.vtp.transfer.TransferService;
import com.google.inject.Inject;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandManager;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.ChannelIdentifier;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import org.slf4j.Logger;

import java.nio.file.Path;

/**
 * DrcomoVTP - Cross-server teleport plugin for Velocity
 * Provides admin commands for precise cross-server player teleportation
 */
@Plugin(
        id = "drcomovtp",
        name = "DrcomoVTP",
        version = "1.0.0",
        description = "Cross-server teleport plugin for Velocity proxy",
        authors = {"Drcomo"}
)
public class DrcomoVTP {

    private final ProxyServer server;
    private final Logger logger;
    private final Path dataDirectory;

    private ConfigManager configManager;
    private LangManager langManager;
    private ReplayProtector replayProtector;
    private BridgeMessagingService messagingService;
    private TransferService transferService;
    private AuditService auditService;

    private ChannelIdentifier channelIdentifier;

    @Inject
    public DrcomoVTP(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory) {
        this.server = server;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        logger.info("Initializing DrcomoVTP...");

        // Initialize configuration
        this.configManager = new ConfigManager(this, dataDirectory);
        if (!configManager.load()) {
            logger.error("Failed to load configuration. Plugin will not function properly.");
            return;
        }

        // Initialize language
        this.langManager = new LangManager(this, dataDirectory);
        if (!langManager.load()) {
            logger.error("Failed to load language configuration. Using defaults.");
        }

        // Initialize channel
        String channelName = configManager.getChannel();
        String[] parts = channelName.split(":");
        if (parts.length != 2) {
            logger.error("Invalid channel format: {}. Expected format: namespace:channel", channelName);
            return;
        }
        this.channelIdentifier = MinecraftChannelIdentifier.create(parts[0], parts[1]);

        // Initialize replay protector
        this.replayProtector = new ReplayProtector(configManager.getNonceCacheSize());

        // Initialize audit service
        this.auditService = new AuditService(this);

        // Initialize messaging service
        this.messagingService = new BridgeMessagingService(this, channelIdentifier);

        // Initialize transfer service
        this.transferService = new TransferService(this);

        // Register plugin messaging channel
        server.getChannelRegistrar().register(channelIdentifier);

        // Register event listeners
        server.getEventManager().register(this, messagingService);

        // Register commands
        registerCommands();

        logger.info("DrcomoVTP initialized successfully.");
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        logger.info("Shutting down DrcomoVTP...");

        // Cancel all pending transfers
        if (transferService != null) {
            transferService.shutdown();
        }

        // Unregister channel
        if (channelIdentifier != null) {
            server.getChannelRegistrar().unregister(channelIdentifier);
        }

        logger.info("DrcomoVTP shutdown complete.");
    }

    private void registerCommands() {
        CommandManager commandManager = server.getCommandManager();

        // Create and register the main command
        BrigadierCommand command = VtpCommand.createCommand(this);
        commandManager.register(
                commandManager.metaBuilder("drcomovtp")
                        .aliases("vtp")
                        .plugin(this)
                        .build(),
                command
        );

        // Register /t shortcut for quick teleport
        BrigadierCommand tpShortcut = VtpCommand.createTpShortcut(this);
        commandManager.register(
                commandManager.metaBuilder("t")
                        .plugin(this)
                        .build(),
                tpShortcut
        );

        logger.info("Commands registered.");
    }

    /**
     * Reload plugin configuration
     * @return true if reload was successful
     */
    public boolean reload() {
        boolean configSuccess = configManager.load();
        boolean langSuccess = langManager.load();

        // Reinitialize replay protector with new cache size
        if (configSuccess) {
            this.replayProtector = new ReplayProtector(configManager.getNonceCacheSize());
        }

        return configSuccess && langSuccess;
    }

    // Getters

    public ProxyServer getServer() {
        return server;
    }

    public Logger getLogger() {
        return logger;
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public LangManager getLangManager() {
        return langManager;
    }

    public ReplayProtector getReplayProtector() {
        return replayProtector;
    }

    public BridgeMessagingService getMessagingService() {
        return messagingService;
    }

    public TransferService getTransferService() {
        return transferService;
    }

    public AuditService getAuditService() {
        return auditService;
    }

    public ChannelIdentifier getChannelIdentifier() {
        return channelIdentifier;
    }
}
