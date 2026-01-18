package cn.drcomo.vtp.protocol;

import cn.drcomo.vtp.transfer.TransferResult;

import java.util.UUID;

/**
 * Teleport response message received from Bridge to Velocity
 */
public class TeleportResponse {

    private final int version;
    private final UUID requestId;
    private final boolean ok;
    private final byte reasonCode;
    private final String reasonText;

    // Location payload (for QUERY_TARGET_LOCATION)
    private final String worldName;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;

    private final byte[] signature;

    private TeleportResponse(int version, UUID requestId, boolean ok, byte reasonCode, String reasonText,
                             String worldName, double x, double y, double z, float yaw, float pitch,
                             byte[] signature) {
        this.version = version;
        this.requestId = requestId;
        this.ok = ok;
        this.reasonCode = reasonCode;
        this.reasonText = reasonText;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.signature = signature;
    }

    /**
     * Create a response from parsed data (success without location)
     */
    public static TeleportResponse success(int version, UUID requestId, byte[] signature) {
        return new TeleportResponse(version, requestId, true, (byte) 0, "OK",
                null, 0, 0, 0, 0, 0, signature);
    }

    /**
     * Create a response from parsed data (success with location)
     */
    public static TeleportResponse successWithLocation(int version, UUID requestId,
                                                        String worldName, double x, double y, double z,
                                                        float yaw, float pitch, byte[] signature) {
        return new TeleportResponse(version, requestId, true, (byte) 0, "OK",
                worldName, x, y, z, yaw, pitch, signature);
    }

    /**
     * Create a response from parsed data (failure)
     */
    public static TeleportResponse failure(int version, UUID requestId, byte reasonCode,
                                           String reasonText, byte[] signature) {
        return new TeleportResponse(version, requestId, false, reasonCode, reasonText,
                null, 0, 0, 0, 0, 0, signature);
    }

    /**
     * Convert to TransferResult
     */
    public TransferResult toTransferResult() {
        if (ok) {
            if (worldName != null) {
                return TransferResult.successWithLocation(worldName, x, y, z, yaw, pitch);
            }
            return TransferResult.success();
        }
        return TransferResult.failure(reasonCode, reasonText);
    }

    // Getters

    public int getVersion() {
        return version;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public boolean isOk() {
        return ok;
    }

    public byte getReasonCode() {
        return reasonCode;
    }

    public String getReasonText() {
        return reasonText;
    }

    public String getWorldName() {
        return worldName;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    public float getYaw() {
        return yaw;
    }

    public float getPitch() {
        return pitch;
    }

    public byte[] getSignature() {
        return signature;
    }

    public boolean hasLocation() {
        return worldName != null;
    }

    @Override
    public String toString() {
        if (ok) {
            if (hasLocation()) {
                return String.format("TeleportResponse{requestId=%s, ok=true, location=%s (%.2f, %.2f, %.2f)}",
                        requestId, worldName, x, y, z);
            }
            return String.format("TeleportResponse{requestId=%s, ok=true}", requestId);
        }
        return String.format("TeleportResponse{requestId=%s, ok=false, reasonCode=%d, reasonText='%s'}",
                requestId, reasonCode, reasonText);
    }
}
