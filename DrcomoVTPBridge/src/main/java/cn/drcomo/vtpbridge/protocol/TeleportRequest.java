package cn.drcomo.vtpbridge.protocol;

import java.util.UUID;

/**
 * 传送请求数据对象
 * <p>
 * 根据 PROTOCOL.md 定义，请求消息格式包含:
 * <ul>
 *   <li>version: 协议版本号</li>
 *   <li>requestId: 请求唯一标识</li>
 *   <li>action: 动作类型枚举</li>
 *   <li>adminUuid: 管理员 UUID</li>
 *   <li>targetUuid: 目标玩家 UUID</li>
 *   <li>timestampEpochMs: 请求时间戳(毫秒)</li>
 *   <li>nonce: 防重放随机数</li>
 *   <li>signature: HMAC-SHA256 签名</li>
 * </ul>
 */
public class TeleportRequest {

    /** 协议版本 */
    public static final int PROTOCOL_VERSION = 1;

    /** 动作枚举 */
    public enum Action {
        TP_ADMIN_TO_TARGET(0),      // 管理员传送到目标
        SUMMON_TARGET_TO_ADMIN(1),  // 召唤目标到管理员
        QUERY_TARGET_LOCATION(2);   // 查询目标位置

        private final byte code;

        Action(int code) {
            this.code = (byte) code;
        }

        public byte getCode() {
            return code;
        }

        public static Action fromCode(byte code) {
            for (Action action : values()) {
                if (action.code == code) {
                    return action;
                }
            }
            return null;
        }
    }

    private final int version;
    private final UUID requestId;
    private final Action action;
    private final UUID adminUuid;
    private final UUID targetUuid;
    private final long timestampEpochMs;
    private final long nonce;
    private final byte[] signature;

    public TeleportRequest(int version, UUID requestId, Action action,
                           UUID adminUuid, UUID targetUuid,
                           long timestampEpochMs, long nonce, byte[] signature) {
        this.version = version;
        this.requestId = requestId;
        this.action = action;
        this.adminUuid = adminUuid;
        this.targetUuid = targetUuid;
        this.timestampEpochMs = timestampEpochMs;
        this.nonce = nonce;
        this.signature = signature;
    }

    // ==================== Getter 方法 ====================

    public int getVersion() {
        return version;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public Action getAction() {
        return action;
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

    @Override
    public String toString() {
        return "TeleportRequest{" +
                "version=" + version +
                ", requestId=" + requestId +
                ", action=" + action +
                ", adminUuid=" + adminUuid +
                ", targetUuid=" + targetUuid +
                ", timestampEpochMs=" + timestampEpochMs +
                ", nonce=" + nonce +
                '}';
    }
}
