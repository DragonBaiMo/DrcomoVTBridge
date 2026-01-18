package cn.drcomo.vtp.protocol;

import cn.drcomo.vtp.transfer.ActionType;

import java.util.UUID;

/**
 * Teleport request message sent from Velocity to Bridge
 * Protocol version: 1
 * Total size: 101 bytes
 */
public class TeleportRequest {

    public static final int PROTOCOL_VERSION = 1;
    public static final int TOTAL_SIZE = 101;

    private final UUID requestId;
    private final ActionType actionType;
    private final UUID adminUuid;
    private final UUID targetUuid;
    private final long timestampEpochMs;
    private final long nonce;

    // Signature is computed separately
    private byte[] signature;

    public TeleportRequest(UUID requestId, ActionType actionType, UUID adminUuid, UUID targetUuid) {
        this.requestId = requestId;
        this.actionType = actionType;
        this.adminUuid = adminUuid;
        this.targetUuid = targetUuid;
        this.timestampEpochMs = System.currentTimeMillis();
        this.nonce = generateNonce();
    }

    /**
     * Generate a secure random nonce
     */
    private static long generateNonce() {
        return java.util.concurrent.ThreadLocalRandom.current().nextLong();
    }

    // Getters

    public int getVersion() {
        return PROTOCOL_VERSION;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public ActionType getActionType() {
        return actionType;
    }

    public UUID getAdminUuid() {
        return adminUuid;
    }

    public UUID getTargetUuid() {
        return targetUuid;
    }

    public long getTimestampEpochMs() {
        return timestampEpochMs;
    }

    public long getNonce() {
        return nonce;
    }

    public byte[] getSignature() {
        return signature;
    }

    public void setSignature(byte[] signature) {
        this.signature = signature;
    }

    @Override
    public String toString() {
        return String.format("TeleportRequest{requestId=%s, action=%s, admin=%s, target=%s}",
                requestId, actionType, adminUuid, targetUuid);
    }
}
