package cn.drcomo.vtpbridge.protocol;

import cn.drcomo.corelib.util.DebugUtil;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 协议编解码器
 * <p>
 * 负责将 TeleportRequest / TeleportResponse 与二进制数据互相转换。
 * 遵循 PROTOCOL.md 定义的二进制布局。
 */
public class ProtocolCodec {

    /** 请求消息总长度 (字节) */
    private static final int REQUEST_LENGTH = 101;

    /** 签名长度 (字节) */
    private static final int SIGNATURE_LENGTH = 32;

    private final DebugUtil logger;

    public ProtocolCodec(DebugUtil logger) {
        this.logger = logger;
    }

    /**
     * 解码请求消息
     *
     * @param data 原始字节数据
     * @return TeleportRequest 对象，解码失败返回 null
     */
    public TeleportRequest decodeRequest(byte[] data) {
        if (data == null || data.length != REQUEST_LENGTH) {
            logger.warn("请求消息长度不正确: expected=" + REQUEST_LENGTH + ", actual=" + (data == null ? 0 : data.length));
            return null;
        }

        try (DataInputStream dis = new DataInputStream(new ByteArrayInputStream(data))) {
            // version (4 bytes)
            int version = dis.readInt();
            if (version != TeleportRequest.PROTOCOL_VERSION) {
                logger.warn("协议版本不匹配: expected=" + TeleportRequest.PROTOCOL_VERSION + ", actual=" + version);
                return null;
            }

            // requestId (16 bytes)
            UUID requestId = readUUID(dis);

            // action (1 byte)
            byte actionCode = dis.readByte();
            TeleportRequest.Action action = TeleportRequest.Action.fromCode(actionCode);
            if (action == null) {
                logger.warn("未知的动作类型: " + actionCode);
                return null;
            }

            // adminUuid (16 bytes)
            UUID adminUuid = readUUID(dis);

            // targetUuid (16 bytes)
            UUID targetUuid = readUUID(dis);

            // timestampEpochMs (8 bytes)
            long timestampEpochMs = dis.readLong();

            // nonce (8 bytes)
            long nonce = dis.readLong();

            // signature (32 bytes)
            byte[] signature = new byte[SIGNATURE_LENGTH];
            dis.readFully(signature);

            return new TeleportRequest(version, requestId, action, adminUuid, targetUuid, timestampEpochMs, nonce, signature);
        } catch (IOException e) {
            logger.error("解码请求消息失败", e);
            return null;
        }
    }

    /**
     * 获取用于签名验证的请求负载字节
     * <p>
     * 签名覆盖字段（按顺序拼接字节）：
     * 1. version (4 bytes)
     * 2. requestId (16 bytes)
     * 3. action (1 byte)
     * 4. adminUuid (16 bytes)
     * 5. targetUuid (16 bytes)
     * 6. timestampEpochMs (8 bytes)
     * 7. nonce (8 bytes)
     */
    public byte[] getRequestSignPayload(TeleportRequest request) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream(69);
             DataOutputStream dos = new DataOutputStream(baos)) {
            dos.writeInt(request.getVersion());
            writeUUID(dos, request.getRequestId());
            dos.writeByte(request.getAction().getCode());
            writeUUID(dos, request.getAdminUuid());
            writeUUID(dos, request.getTargetUuid());
            dos.writeLong(request.getTimestampEpochMs());
            dos.writeLong(request.getNonce());
            return baos.toByteArray();
        } catch (IOException e) {
            logger.error("构建请求签名负载失败", e);
            return new byte[0];
        }
    }

    /**
     * 编码响应消息
     *
     * @param response 响应对象
     * @param signer   签名器
     * @return 编码后的字节数组
     */
    public byte[] encodeResponse(TeleportResponse response, HmacSigner signer) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             DataOutputStream dos = new DataOutputStream(baos)) {

            // 构建待签名的数据
            ByteArrayOutputStream signPayloadStream = new ByteArrayOutputStream();
            DataOutputStream signDos = new DataOutputStream(signPayloadStream);

            // version (4 bytes)
            dos.writeInt(response.getVersion());
            signDos.writeInt(response.getVersion());

            // requestId (16 bytes)
            writeUUID(dos, response.getRequestId());
            writeUUID(signDos, response.getRequestId());

            // ok (1 byte)
            dos.writeBoolean(response.isOk());
            signDos.writeByte(response.isOk() ? 1 : 0);

            // reasonCode (1 byte)
            dos.writeByte(response.getReasonCode().getCode());
            signDos.writeByte(response.getReasonCode().getCode());

            // reasonText (UTF-8, length-prefixed)
            byte[] reasonBytes = response.getReasonText().getBytes(StandardCharsets.UTF_8);
            dos.writeShort(reasonBytes.length);
            dos.write(reasonBytes);

            // payload (if any)
            byte[] payloadBytes = new byte[0];
            if (response.getPayload() != null) {
                TeleportResponse.LocationPayload payload = response.getPayload();
                ByteArrayOutputStream payloadBaos = new ByteArrayOutputStream();
                DataOutputStream payloadDos = new DataOutputStream(payloadBaos);

                // worldName (UTF-8, length-prefixed)
                byte[] worldNameBytes = payload.getWorldName().getBytes(StandardCharsets.UTF_8);
                payloadDos.writeShort(worldNameBytes.length);
                payloadDos.write(worldNameBytes);

                // x, y, z (double)
                payloadDos.writeDouble(payload.getX());
                payloadDos.writeDouble(payload.getY());
                payloadDos.writeDouble(payload.getZ());

                // yaw, pitch (float)
                payloadDos.writeFloat(payload.getYaw());
                payloadDos.writeFloat(payload.getPitch());

                payloadBytes = payloadBaos.toByteArray();
            }

            // 写入 payload 长度和内容
            dos.writeShort(payloadBytes.length);
            dos.write(payloadBytes);

            // 将 payload 也加入签名负载
            signDos.write(payloadBytes);

            // 计算签名
            byte[] signPayload = signPayloadStream.toByteArray();
            byte[] signature = signer.sign(signPayload);

            // signature (32 bytes)
            dos.write(signature);

            return baos.toByteArray();
        } catch (IOException e) {
            logger.error("编码响应消息失败", e);
            return new byte[0];
        }
    }

    // ==================== 私有辅助方法 ====================

    private UUID readUUID(DataInputStream dis) throws IOException {
        long mostSigBits = dis.readLong();
        long leastSigBits = dis.readLong();
        return new UUID(mostSigBits, leastSigBits);
    }

    private void writeUUID(DataOutputStream dos, UUID uuid) throws IOException {
        dos.writeLong(uuid.getMostSignificantBits());
        dos.writeLong(uuid.getLeastSignificantBits());
    }
}
