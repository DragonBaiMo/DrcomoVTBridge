package cn.drcomo.vtp.audit;

import cn.drcomo.vtp.DrcomoVTP;
import cn.drcomo.vtp.transfer.TransferContext;
import cn.drcomo.vtp.transfer.TransferResult;
import cn.drcomo.vtp.util.TimeUtil;

/**
 * Audit service for logging transfer operations
 */
public class AuditService {

    private final DrcomoVTP plugin;

    public AuditService(DrcomoVTP plugin) {
        this.plugin = plugin;
    }

    /**
     * Log a completed transfer
     * @param context the transfer context
     * @param result the transfer result
     */
    public void logTransfer(TransferContext context, TransferResult result) {
        if (!plugin.getConfigManager().isAuditEnabled()) {
            return;
        }

        String action = context.getActionType().name();
        String admin = context.getAdmin().getUsername();
        String target = context.getTarget().getUsername();
        String status = result.isSuccess() ? "SUCCESS" : "FAILED";
        long elapsed = context.getElapsedMs();

        StringBuilder sb = new StringBuilder();
        sb.append("[AUDIT] ");
        sb.append(action);
        sb.append(" | Admin: ").append(admin);
        sb.append(" | Target: ").append(target);
        sb.append(" | Status: ").append(status);

        if (!result.isSuccess()) {
            sb.append(" | Reason: ").append(result.getReasonText());
        }

        if (result.hasLocation()) {
            sb.append(" | Location: ").append(result.formatLocation());
        }

        sb.append(" | Elapsed: ").append(TimeUtil.formatDuration(elapsed));
        sb.append(" | RequestId: ").append(context.getRequestId());

        plugin.getLogger().info(sb.toString());
    }

    /**
     * Log a security event
     * @param event the event type
     * @param details additional details
     */
    public void logSecurity(String event, String details) {
        if (!plugin.getConfigManager().isAuditEnabled()) {
            return;
        }

        plugin.getLogger().warn("[SECURITY] {} | {}", event, details);
    }

    /**
     * Log a replay attack detection
     * @param nonce the replayed nonce
     * @param source the source identifier
     */
    public void logReplayAttack(long nonce, String source) {
        logSecurity("REPLAY_ATTACK", String.format("Nonce: %d | Source: %s", nonce, source));
    }

    /**
     * Log an invalid signature
     * @param requestId the request ID
     * @param source the source identifier
     */
    public void logInvalidSignature(String requestId, String source) {
        logSecurity("INVALID_SIGNATURE", String.format("RequestId: %s | Source: %s", requestId, source));
    }

    /**
     * Log a timestamp violation
     * @param requestId the request ID
     * @param timestampMs the invalid timestamp
     * @param windowMs the allowed window
     */
    public void logTimestampViolation(String requestId, long timestampMs, long windowMs) {
        long now = System.currentTimeMillis();
        long drift = now - timestampMs;
        logSecurity("TIMESTAMP_VIOLATION",
                String.format("RequestId: %s | Drift: %dms | Window: %dms",
                        requestId, drift, windowMs));
    }
}
