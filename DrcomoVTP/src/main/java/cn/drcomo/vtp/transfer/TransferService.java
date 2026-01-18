package cn.drcomo.vtp.transfer;

import cn.drcomo.vtp.DrcomoVTP;
import cn.drcomo.vtp.config.ConfigManager;
import cn.drcomo.vtp.protocol.TeleportRequest;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;

/**
 * Service for managing transfer operations
 * Handles state machine, request tracking, and timeouts
 */
public class TransferService {

    private final DrcomoVTP plugin;
    private final ConfigManager config;

    // Active transfers indexed by request ID
    private final Map<UUID, TransferContext> activeTransfers = new ConcurrentHashMap<>();

    // Active transfers indexed by admin player UUID (for cancellation)
    private final Map<UUID, TransferContext> adminTransfers = new ConcurrentHashMap<>();

    // Scheduler for timeout handling
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "DrcomoVTP-Scheduler");
        t.setDaemon(true);
        return t;
    });

    private final ConnectionService connectionService;

    public TransferService(DrcomoVTP plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfigManager();
        this.connectionService = new ConnectionService(plugin);
    }

    /**
     * Start a transfer operation
     * @param actionType the action to perform
     * @param admin the admin player initiating the request
     * @param target the target player
     * @return future containing the result
     */
    public CompletableFuture<TransferResult> startTransfer(ActionType actionType, Player admin, Player target) {
        // Generate request ID
        UUID requestId = UUID.randomUUID();

        // Get origin server
        RegisteredServer originServer = admin.getCurrentServer()
                .map(conn -> conn.getServer())
                .orElse(null);

        // Get target server
        RegisteredServer targetServer = target.getCurrentServer()
                .map(conn -> conn.getServer())
                .orElse(null);

        if (targetServer == null) {
            return CompletableFuture.completedFuture(
                    TransferResult.failure((byte) 1, "Target player is not connected to any server"));
        }

        // Check if server is allowed
        if (!config.isServerAllowed(targetServer.getServerInfo().getName())) {
            return CompletableFuture.completedFuture(
                    TransferResult.failure((byte) 5, "Target server is not in allowed list"));
        }

        // Cancel previous transfer for this admin if enabled
        if (config.isCancelPreviousOnNewRequest()) {
            cancelAdminTransfers(admin.getUniqueId());
        }

        // Create transfer context
        TransferContext context = new TransferContext(requestId, actionType, admin, target, originServer);
        context.setTargetServer(targetServer);

        // Register transfer
        activeTransfers.put(requestId, context);
        adminTransfers.put(admin.getUniqueId(), context);

        // Start state machine
        if (!context.transitionState(TransferState.IDLE, TransferState.CONNECTING)) {
            return CompletableFuture.completedFuture(
                    TransferResult.failure((byte) 8, "Failed to start transfer"));
        }

        // Set up timeout
        long totalTimeout = config.getConnectTimeoutMs() + config.getTpTimeoutMs();
        ScheduledFuture<?> timeoutTask = scheduler.schedule(() -> {
            handleTimeout(context);
        }, totalTimeout, TimeUnit.MILLISECONDS);
        context.setTimeoutTask(timeoutTask);

        // Log transfer start
        plugin.getLogger().debug("Starting transfer: {}", context);

        // For TP_ADMIN_TO_TARGET, we may need to connect admin to target's server first
        if (actionType == ActionType.TP_ADMIN_TO_TARGET) {
            handleTpAdminToTarget(context);
        } else if (actionType == ActionType.SUMMON_TARGET_TO_ADMIN) {
            handleSummonTargetToAdmin(context);
        } else if (actionType == ActionType.QUERY_TARGET_LOCATION) {
            handleQueryLocation(context);
        }

        return context.getFuture();
    }

    private void handleTpAdminToTarget(TransferContext context) {
        Player admin = context.getAdmin();
        RegisteredServer targetServer = context.getTargetServer();
        RegisteredServer currentServer = admin.getCurrentServer()
                .map(conn -> conn.getServer())
                .orElse(null);

        // Check if admin is already on target server
        if (currentServer != null && currentServer.equals(targetServer)) {
            // Same server - use fast path immediately
            sendTeleportRequestFastPath(context);
        } else {
            // Need to connect admin to target server first
            connectionService.connectPlayer(admin, targetServer).thenAccept(connected -> {
                if (connected) {
                    // Connection successful - wait for player to fully load, then send teleport
                    scheduler.schedule(() -> {
                        sendTeleportRequestFastPath(context);
                    }, 1000, TimeUnit.MILLISECONDS);
                } else {
                    // Connection failed
                    context.complete(TransferResult.failure((byte) 2, "Failed to connect to target server"));
                    cleanup(context);
                }
            });
        }
    }

    private void handleSummonTargetToAdmin(TransferContext context) {
        Player target = context.getTarget();
        RegisteredServer adminServer = context.getAdmin().getCurrentServer()
                .map(conn -> conn.getServer())
                .orElse(null);

        if (adminServer == null) {
            context.complete(TransferResult.failure((byte) 8, "Admin is not connected to any server"));
            cleanup(context);
            return;
        }

        RegisteredServer targetCurrentServer = target.getCurrentServer()
                .map(conn -> conn.getServer())
                .orElse(null);

        // Check if target is already on admin's server
        if (targetCurrentServer != null && targetCurrentServer.equals(adminServer)) {
            // Same server - use fast path immediately
            sendTeleportRequestFastPath(context);
        } else {
            // Need to connect target to admin's server first
            connectionService.connectPlayer(target, adminServer).thenAccept(connected -> {
                if (connected) {
                    // Connection successful - wait for player to fully load, then send teleport
                    scheduler.schedule(() -> {
                        sendTeleportRequestFastPath(context);
                    }, 1000, TimeUnit.MILLISECONDS);
                } else {
                    // Connection failed
                    context.complete(TransferResult.failure((byte) 2, "Failed to connect target to your server"));
                    cleanup(context);
                }
            });
        }
    }

    private void handleQueryLocation(TransferContext context) {
        // Query doesn't need server connection, just send request
        transitionToTeleporting(context);
    }

    private void transitionToTeleporting(TransferContext context) {
        if (context.isTerminal()) {
            return;
        }

        if (!context.transitionState(TransferState.CONNECTING, TransferState.TELEPORTING)) {
            // May have been cancelled
            if (!context.isTerminal()) {
                context.complete(TransferResult.failure((byte) 8, "Failed to transition to teleporting state"));
                cleanup(context);
            }
            return;
        }

        // Send teleport request via plugin messaging
        sendTeleportRequest(context);
    }

    private void sendTeleportRequest(TransferContext context) {
        // Build request
        TeleportRequest request = new TeleportRequest(
                context.getRequestId(),
                context.getActionType(),
                context.getAdmin().getUniqueId(),
                context.getTarget().getUniqueId()
        );

        // Send via messaging service
        boolean sent = plugin.getMessagingService().sendRequest(context.getTarget(), request);

        if (!sent) {
            context.complete(TransferResult.failure((byte) 7, "Failed to send request - bridge not ready"));
            cleanup(context);
        }
    }

    /**
     * Fast path for same-server teleports.
     * Sends the request to Bridge and immediately returns success to the player.
     * Bridge will execute the teleport asynchronously.
     * This eliminates the round-trip delay for same-server teleports.
     */
    private void sendTeleportRequestFastPath(TransferContext context) {
        if (context.isTerminal()) {
            return;
        }

        // Skip state transition, go directly to sending
        context.transitionState(TransferState.CONNECTING, TransferState.TELEPORTING);

        // Build request
        TeleportRequest request = new TeleportRequest(
                context.getRequestId(),
                context.getActionType(),
                context.getAdmin().getUniqueId(),
                context.getTarget().getUniqueId()
        );

        // Send via messaging service
        boolean sent = plugin.getMessagingService().sendRequest(context.getTarget(), request);

        if (!sent) {
            context.complete(TransferResult.failure((byte) 7, "Failed to send request - bridge not ready"));
            cleanup(context);
            return;
        }

        // Fast path: immediately complete with success (assume Bridge will handle it)
        // Cancel timeout since we're not waiting for response
        if (context.getTimeoutTask() != null) {
            context.getTimeoutTask().cancel(false);
        }

        // Return success immediately - Bridge will execute the actual teleport
        context.complete(TransferResult.success());
        cleanup(context);

        plugin.getLogger().debug("Fast path teleport sent for same-server: {}", context.getRequestId());
    }

    private void handleTimeout(TransferContext context) {
        if (context.isTerminal()) {
            return;
        }

        plugin.getLogger().warn("Transfer timed out: {}", context);
        context.complete(TransferResult.timeout());
        cleanup(context);

        // Handle fallback if enabled
        if (config.isOnFailReturnOrigin() && context.getOriginServer() != null) {
            Player admin = context.getAdmin();
            if (admin.isActive()) {
                connectionService.connectPlayer(admin, context.getOriginServer());
            }
        }
    }

    /**
     * Handle a response from the bridge plugin
     * @param requestId the request ID
     * @param result the transfer result
     */
    public void handleResponse(UUID requestId, TransferResult result) {
        TransferContext context = activeTransfers.get(requestId);
        if (context == null) {
            plugin.getLogger().debug("Received response for unknown request: {}", requestId);
            return;
        }

        if (context.isTerminal()) {
            plugin.getLogger().debug("Received response for already-completed request: {}", requestId);
            return;
        }

        plugin.getLogger().debug("Received response for request {}: {}", requestId, result);
        context.complete(result);
        cleanup(context);

        // Audit log
        if (config.isAuditEnabled()) {
            plugin.getAuditService().logTransfer(context, result);
        }
    }

    /**
     * Cancel all active transfers for an admin
     * @param adminUuid the admin's UUID
     */
    public void cancelAdminTransfers(UUID adminUuid) {
        TransferContext context = adminTransfers.remove(adminUuid);
        if (context != null && !context.isTerminal()) {
            context.cancel();
            activeTransfers.remove(context.getRequestId());
            plugin.getLogger().debug("Cancelled previous transfer for admin: {}", adminUuid);
        }
    }

    /**
     * Get active transfer by request ID
     * @param requestId the request ID
     * @return the transfer context if found
     */
    public Optional<TransferContext> getTransfer(UUID requestId) {
        return Optional.ofNullable(activeTransfers.get(requestId));
    }

    private void cleanup(TransferContext context) {
        activeTransfers.remove(context.getRequestId());
        adminTransfers.remove(context.getAdmin().getUniqueId());
    }

    /**
     * Shutdown the transfer service
     */
    public void shutdown() {
        // Cancel all active transfers
        for (TransferContext context : activeTransfers.values()) {
            if (!context.isTerminal()) {
                context.cancel();
            }
        }
        activeTransfers.clear();
        adminTransfers.clear();

        // Shutdown scheduler
        scheduler.shutdownNow();
    }
}
