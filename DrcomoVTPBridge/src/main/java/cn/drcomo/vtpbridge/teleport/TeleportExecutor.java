package cn.drcomo.vtpbridge.teleport;

import cn.drcomo.corelib.util.DebugUtil;
import cn.drcomo.vtpbridge.DrcomoVTPBridge;
import cn.drcomo.vtpbridge.audit.AuditSink;
import cn.drcomo.vtpbridge.protocol.TeleportRequest;
import cn.drcomo.vtpbridge.protocol.TeleportResponse;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 传送执行器
 * <p>
 * 负责执行实际的传送操作，处理不同的 Action 类型。
 */
public class TeleportExecutor {

    private final DrcomoVTPBridge plugin;
    private final SafeTeleportService safeTeleportService;
    private final RestrictionService restrictionService;
    private final AuditSink auditSink;
    private final DebugUtil logger;

    /** 玩家状态跟踪 */
    private final Map<UUID, TeleportState> playerStates = new ConcurrentHashMap<>();

    public TeleportExecutor(DrcomoVTPBridge plugin,
                            SafeTeleportService safeTeleportService,
                            RestrictionService restrictionService,
                            AuditSink auditSink,
                            DebugUtil logger) {
        this.plugin = plugin;
        this.safeTeleportService = safeTeleportService;
        this.restrictionService = restrictionService;
        this.auditSink = auditSink;
        this.logger = logger;
    }

    /**
     * 执行传送请求
     *
     * @param request 传送请求
     * @return 传送响应
     */
    public TeleportResponse execute(TeleportRequest request) {
        logger.debug("执行传送请求: " + request);

        switch (request.getAction()) {
            case TP_ADMIN_TO_TARGET -> {
                // 异步执行，带重试
                scheduleWithRetry(request, this::doTpAdminToTarget, 0);
                // 立即返回成功（实际传送在异步执行）
                return TeleportResponse.success(request.getRequestId(), null);
            }
            case SUMMON_TARGET_TO_ADMIN -> {
                // 异步执行，带重试
                scheduleWithRetry(request, this::doSummonTargetToAdmin, 0);
                // 立即返回成功（实际传送在异步执行）
                return TeleportResponse.success(request.getRequestId(), null);
            }
            case QUERY_TARGET_LOCATION -> {
                // Query 需要返回实际位置，同步执行
                return doQueryTargetLocationSync(request);
            }
        }
        return TeleportResponse.failure(request.getRequestId(),
                TeleportResponse.ReasonCode.INTERNAL_ERROR, "Unknown action");
    }

    private static final int MAX_RETRY = 10;
    private static final long RETRY_DELAY_TICKS = 4; // 4 ticks = 200ms

    @FunctionalInterface
    private interface TeleportAction {
        boolean execute(TeleportRequest request);
    }

    /**
     * 异步调度传送，带重试
     */
    private void scheduleWithRetry(TeleportRequest request, TeleportAction action, int attempt) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            boolean success = action.execute(request);
            if (!success && attempt < MAX_RETRY) {
                // 重试
                scheduleWithRetry(request, action, attempt + 1);
            }
        }, attempt == 0 ? 0 : RETRY_DELAY_TICKS);
    }

    /**
     * 执行管理员传送到目标
     * @return true 成功或确定失败，false 需要重试
     */
    private boolean doTpAdminToTarget(TeleportRequest request) {
        UUID adminUuid = request.getAdminUuid();
        UUID targetUuid = request.getTargetUuid();

        Player admin = Bukkit.getPlayer(adminUuid);
        Player target = Bukkit.getPlayer(targetUuid);

        // 玩家还没加载，需要重试
        if (admin == null || !admin.isOnline()) {
            logger.debug("Admin 未就绪，重试: " + adminUuid);
            return false;
        }

        if (target == null || !target.isOnline()) {
            logger.debug("Target 未就绪: " + targetUuid);
            return true; // 目标不在线，不重试
        }

        Location targetLocation = target.getLocation();
        admin.teleport(targetLocation);
        updatePlayerState(adminUuid, TeleportState.State.SUCCESS, target.getName());
        auditSink.log("TP_SUCCESS", request, targetLocation);
        logger.debug("传送成功: " + admin.getName() + " -> " + target.getName());
        return true;
    }

    /**
     * 执行召唤目标到管理员
     * @return true 成功或确定失败，false 需要重试
     */
    private boolean doSummonTargetToAdmin(TeleportRequest request) {
        UUID adminUuid = request.getAdminUuid();
        UUID targetUuid = request.getTargetUuid();

        Player admin = Bukkit.getPlayer(adminUuid);
        Player target = Bukkit.getPlayer(targetUuid);

        if (admin == null || !admin.isOnline()) {
            logger.debug("Admin 未就绪: " + adminUuid);
            return true; // admin 不在线，不重试
        }

        // 目标玩家还没加载，需要重试
        if (target == null || !target.isOnline()) {
            logger.debug("Target 未就绪，重试: " + targetUuid);
            return false;
        }

        Location adminLocation = admin.getLocation();
        target.teleport(adminLocation);
        updatePlayerState(targetUuid, TeleportState.State.SUCCESS, admin.getName());
        auditSink.log("SUMMON_SUCCESS", request, adminLocation);
        logger.debug("召唤成功: " + target.getName() + " -> " + admin.getName());
        return true;
    }

    /**
     * 查询目标位置（同步执行，返回实际位置）
     */
    private TeleportResponse doQueryTargetLocationSync(TeleportRequest request) {
        UUID targetUuid = request.getTargetUuid();
        Player target = Bukkit.getPlayer(targetUuid);

        if (target == null || !target.isOnline()) {
            return TeleportResponse.failure(request.getRequestId(),
                    TeleportResponse.ReasonCode.OFFLINE,
                    "Target player is not online on this server");
        }

        Location location = target.getLocation();
        auditSink.log("QUERY_SUCCESS", request, location);
        return TeleportResponse.success(request.getRequestId(), location);
    }

    /**
     * 更新玩家传送状态
     */
    private void updatePlayerState(UUID playerUuid, TeleportState.State state, String lastTarget) {
        playerStates.put(playerUuid, new TeleportState(state, lastTarget, System.currentTimeMillis()));
    }

    /**
     * 获取玩家传送状态
     */
    public TeleportState getPlayerState(UUID playerUuid) {
        return playerStates.get(playerUuid);
    }

    /**
     * 玩家传送状态
     */
    public static class TeleportState {
        public enum State {
            IDLE, PENDING, SUCCESS, FAILED
        }

        private final State state;
        private final String lastTarget;
        private final long timestamp;

        public TeleportState(State state, String lastTarget, long timestamp) {
            this.state = state;
            this.lastTarget = lastTarget;
            this.timestamp = timestamp;
        }

        public State getState() { return state; }
        public String getLastTarget() { return lastTarget; }
        public long getTimestamp() { return timestamp; }
    }
}
