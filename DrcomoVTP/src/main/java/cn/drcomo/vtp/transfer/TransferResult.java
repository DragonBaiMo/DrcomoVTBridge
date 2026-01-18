package cn.drcomo.vtp.transfer;

import java.util.Optional;
import java.util.UUID;

/**
 * Result of a transfer operation
 * Contains success status, reason code, and optional location data
 */
public class TransferResult {

    private final boolean success;
    private final byte reasonCode;
    private final String reasonText;

    // Location data (for QUERY_TARGET_LOCATION)
    private final String worldName;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;

    private TransferResult(boolean success, byte reasonCode, String reasonText,
                           String worldName, double x, double y, double z,
                           float yaw, float pitch) {
        this.success = success;
        this.reasonCode = reasonCode;
        this.reasonText = reasonText;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    /**
     * Create a success result
     */
    public static TransferResult success() {
        return new TransferResult(true, (byte) 0, "OK",
                null, 0, 0, 0, 0, 0);
    }

    /**
     * Create a success result with location data
     */
    public static TransferResult successWithLocation(String worldName, double x, double y, double z,
                                                      float yaw, float pitch) {
        return new TransferResult(true, (byte) 0, "OK",
                worldName, x, y, z, yaw, pitch);
    }

    /**
     * Create a failure result
     */
    public static TransferResult failure(byte reasonCode, String reasonText) {
        return new TransferResult(false, reasonCode, reasonText,
                null, 0, 0, 0, 0, 0);
    }

    /**
     * Create a timeout result
     */
    public static TransferResult timeout() {
        return failure((byte) 3, "Request timed out");
    }

    /**
     * Create a cancelled result
     */
    public static TransferResult cancelled() {
        return failure((byte) -1, "Request was cancelled");
    }

    // Getters

    public boolean isSuccess() {
        return success;
    }

    public byte getReasonCode() {
        return reasonCode;
    }

    public String getReasonText() {
        return reasonText;
    }

    public Optional<String> getWorldName() {
        return Optional.ofNullable(worldName);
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

    public boolean hasLocation() {
        return worldName != null;
    }

    /**
     * Format location as string
     * @return formatted location string or empty if no location
     */
    public String formatLocation() {
        if (!hasLocation()) {
            return "";
        }
        return String.format("%s (%.2f, %.2f, %.2f)", worldName, x, y, z);
    }

    @Override
    public String toString() {
        if (success) {
            if (hasLocation()) {
                return "TransferResult{success=true, location=" + formatLocation() + "}";
            }
            return "TransferResult{success=true}";
        }
        return "TransferResult{success=false, reasonCode=" + reasonCode + ", reasonText='" + reasonText + "'}";
    }
}
