package cn.drcomo.vtpbridge.protocol;

import org.bukkit.Location;

import java.util.UUID;

/**
 * 传送响应数据对象
 * <p>
 * 根据 PROTOCOL.md 定义，响应消息格式包含:
 * <ul>
 *   <li>version: 协议版本号</li>
 *   <li>requestId: 请求唯一标识</li>
 *   <li>ok: 是否成功</li>
 *   <li>reasonCode: 失败原因枚举</li>
 *   <li>reasonText: 可读失败原因</li>
 *   <li>payload: 可选负载数据</li>
 *   <li>signature: HMAC-SHA256 签名</li>
 * </ul>
 */
public class TeleportResponse {

    /** 响应原因码 */
    public enum ReasonCode {
        OK(0),
        OFFLINE(1),
        SERVER_DOWN(2),
        TIMEOUT(3),
        NO_PERMISSION(4),
        WORLD_BLOCKED(5),
        UNSAFE_LOCATION(6),
        BRIDGE_NOT_READY(7),
        INTERNAL_ERROR(8);

        private final byte code;

        ReasonCode(int code) {
            this.code = (byte) code;
        }

        public byte getCode() {
            return code;
        }

        public static ReasonCode fromCode(byte code) {
            for (ReasonCode rc : values()) {
                if (rc.code == code) {
                    return rc;
                }
            }
            return INTERNAL_ERROR;
        }
    }

    private final int version;
    private final UUID requestId;
    private final boolean ok;
    private final ReasonCode reasonCode;
    private final String reasonText;
    private final LocationPayload payload;

    private TeleportResponse(Builder builder) {
        this.version = builder.version;
        this.requestId = builder.requestId;
        this.ok = builder.ok;
        this.reasonCode = builder.reasonCode;
        this.reasonText = builder.reasonText;
        this.payload = builder.payload;
    }

    /**
     * 位置负载数据 (仅 QUERY_TARGET_LOCATION 成功时使用)
     */
    public static class LocationPayload {
        private final String worldName;
        private final double x;
        private final double y;
        private final double z;
        private final float yaw;
        private final float pitch;

        public LocationPayload(String worldName, double x, double y, double z, float yaw, float pitch) {
            this.worldName = worldName;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }

        public static LocationPayload fromLocation(Location loc) {
            return new LocationPayload(
                    loc.getWorld().getName(),
                    loc.getX(),
                    loc.getY(),
                    loc.getZ(),
                    loc.getYaw(),
                    loc.getPitch()
            );
        }

        public String getWorldName() { return worldName; }
        public double getX() { return x; }
        public double getY() { return y; }
        public double getZ() { return z; }
        public float getYaw() { return yaw; }
        public float getPitch() { return pitch; }
    }

    // ==================== 工厂方法 ====================

    public static TeleportResponse success(UUID requestId) {
        return new Builder()
                .version(TeleportRequest.PROTOCOL_VERSION)
                .requestId(requestId)
                .ok(true)
                .reasonCode(ReasonCode.OK)
                .reasonText("Success")
                .build();
    }

    public static TeleportResponse success(UUID requestId, Location location) {
        return new Builder()
                .version(TeleportRequest.PROTOCOL_VERSION)
                .requestId(requestId)
                .ok(true)
                .reasonCode(ReasonCode.OK)
                .reasonText("Success")
                .payload(LocationPayload.fromLocation(location))
                .build();
    }

    public static TeleportResponse failure(UUID requestId, ReasonCode code, String reason) {
        return new Builder()
                .version(TeleportRequest.PROTOCOL_VERSION)
                .requestId(requestId)
                .ok(false)
                .reasonCode(code)
                .reasonText(reason)
                .build();
    }

    // ==================== Getter 方法 ====================

    public int getVersion() {
        return version;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public boolean isOk() {
        return ok;
    }

    public ReasonCode getReasonCode() {
        return reasonCode;
    }

    public String getReasonText() {
        return reasonText;
    }

    public LocationPayload getPayload() {
        return payload;
    }

    // ==================== Builder ====================

    public static class Builder {
        private int version = TeleportRequest.PROTOCOL_VERSION;
        private UUID requestId;
        private boolean ok;
        private ReasonCode reasonCode = ReasonCode.OK;
        private String reasonText = "";
        private LocationPayload payload;

        public Builder version(int version) {
            this.version = version;
            return this;
        }

        public Builder requestId(UUID requestId) {
            this.requestId = requestId;
            return this;
        }

        public Builder ok(boolean ok) {
            this.ok = ok;
            return this;
        }

        public Builder reasonCode(ReasonCode reasonCode) {
            this.reasonCode = reasonCode;
            return this;
        }

        public Builder reasonText(String reasonText) {
            this.reasonText = reasonText;
            return this;
        }

        public Builder payload(LocationPayload payload) {
            this.payload = payload;
            return this;
        }

        public TeleportResponse build() {
            return new TeleportResponse(this);
        }
    }

    @Override
    public String toString() {
        return "TeleportResponse{" +
                "version=" + version +
                ", requestId=" + requestId +
                ", ok=" + ok +
                ", reasonCode=" + reasonCode +
                ", reasonText='" + reasonText + '\'' +
                '}';
    }
}
