package cn.drcomo.vtpbridge.audit;

import cn.drcomo.corelib.async.AsyncTaskManager;
import cn.drcomo.corelib.util.DebugUtil;
import cn.drcomo.vtpbridge.DrcomoVTPBridge;
import cn.drcomo.vtpbridge.config.BridgeConfigManager;
import cn.drcomo.vtpbridge.protocol.TeleportRequest;
import org.bukkit.Location;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 审计日志服务
 * <p>
 * 异步写入审计日志到文件，记录所有传送操作。
 */
public class AuditSink {

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");

    private final DrcomoVTPBridge plugin;
    private final BridgeConfigManager configManager;
    private final AsyncTaskManager asyncManager;
    private final DebugUtil logger;

    private PrintWriter writer;
    private boolean enabled;

    public AuditSink(DrcomoVTPBridge plugin,
                     BridgeConfigManager configManager,
                     AsyncTaskManager asyncManager,
                     DebugUtil logger) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.asyncManager = asyncManager;
        this.logger = logger;

        this.enabled = configManager.isAuditEnabled();

        if (enabled) {
            initWriter();
        }
    }

    /**
     * 初始化审计日志写入器
     */
    private void initWriter() {
        try {
            String filePath = configManager.getAuditFilePath();
            File auditFile = new File(plugin.getDataFolder(), filePath);

            // 确保父目录存在
            File parentDir = auditFile.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                if (parentDir.mkdirs()) {
                    logger.debug("创建审计日志目录: " + parentDir.getPath());
                }
            }

            // 追加模式打开
            writer = new PrintWriter(new FileWriter(auditFile, true), true);
            logger.info("审计日志已启用: " + auditFile.getPath());
        } catch (IOException e) {
            logger.error("初始化审计日志失败", e);
            enabled = false;
        }
    }

    /**
     * 记录审计日志
     *
     * @param event    事件类型
     * @param request  传送请求
     * @param location 相关位置 (可为 null)
     */
    public void log(String event, TeleportRequest request, Location location) {
        if (!enabled || writer == null) {
            return;
        }

        // 异步写入
        asyncManager.runAsync(() -> writeLog(event, request, location));
    }

    /**
     * 实际写入日志
     */
    private synchronized void writeLog(String event, TeleportRequest request, Location location) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("[").append(DATE_FORMAT.format(new Date())).append("] ");
            sb.append(event).append(" | ");
            sb.append("RequestId=").append(request.getRequestId()).append(" | ");
            sb.append("Action=").append(request.getAction()).append(" | ");
            sb.append("Admin=").append(request.getAdminUuid()).append(" | ");
            sb.append("Target=").append(request.getTargetUuid());

            if (location != null) {
                sb.append(" | Location=");
                sb.append(location.getWorld() != null ? location.getWorld().getName() : "null");
                sb.append(String.format(" (%.2f, %.2f, %.2f)", location.getX(), location.getY(), location.getZ()));
            }

            writer.println(sb.toString());
            logger.debug("审计日志已写入: " + event);
        } catch (Exception e) {
            logger.error("写入审计日志失败", e);
        }
    }

    /**
     * 记录简单消息
     *
     * @param message 日志消息
     */
    public void log(String message) {
        if (!enabled || writer == null) {
            return;
        }

        asyncManager.runAsync(() -> {
            synchronized (this) {
                writer.println("[" + DATE_FORMAT.format(new Date()) + "] " + message);
            }
        });
    }

    /**
     * 关闭审计日志
     */
    public void close() {
        if (writer != null) {
            writer.flush();
            writer.close();
            writer = null;
            logger.debug("审计日志已关闭");
        }
    }

    /**
     * 检查审计日志是否启用
     */
    public boolean isEnabled() {
        return enabled;
    }
}
