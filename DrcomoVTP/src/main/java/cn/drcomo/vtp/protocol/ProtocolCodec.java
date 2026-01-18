package cn.drcomo.vtp.protocol;

import cn.drcomo.vtp.util.ByteBufUtil;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Protocol codec for encoding/decoding teleport messages
 * Handles binary serialization according to PROTOCOL.md specification
 */
public class ProtocolCodec {

    private final HmacSigner signer;

    public ProtocolCodec(byte[] hmacSecret) {
        this.signer = new HmacSigner(hmacSecret);
    }

    /**
     * Encode a teleport request to bytes
     * Total size: 101 bytes
     *
     * Layout:
     * [4 bytes: version]
     * [16 bytes: requestId]
     * [1 byte: action]
     * [16 bytes: adminUuid]
     * [16 bytes: targetUuid]
     * [8 bytes: timestampEpochMs]
     * [8 bytes: nonce]
     * [32 bytes: signature]
     */
    public byte[] encodeRequest(TeleportRequest request) {
        // Build payload for signing (69 bytes without signature)
        ByteBuffer signPayload = ByteBuffer.allocate(69);
        signPayload.putInt(request.getVersion());
        ByteBufUtil.putUuid(signPayload, request.getRequestId());
        signPayload.put(request.getActionType().getActionByte());
        ByteBufUtil.putUuid(signPayload, request.getAdminUuid());
        ByteBufUtil.putUuid(signPayload, request.getTargetUuid());
        signPayload.putLong(request.getTimestampEpochMs());
        signPayload.putLong(request.getNonce());

        // Compute signature
        byte[] signature = signer.sign(signPayload.array());
        request.setSignature(signature);

        // Build final message (101 bytes)
        ByteBuffer message = ByteBuffer.allocate(TeleportRequest.TOTAL_SIZE);
        message.put(signPayload.array());
        message.put(signature);

        return message.array();
    }

    /**
     * Decode a teleport response from bytes
     *
     * Layout:
     * [4 bytes: version]
     * [16 bytes: requestId]
     * [1 byte: ok]
     * [1 byte: reasonCode]
     * [2 bytes: reasonText length] + [n bytes: reasonText]
     * [2 bytes: payload length] + [n bytes: payload] (optional)
     * [32 bytes: signature]
     */
    public TeleportResponse decodeResponse(byte[] data) throws IOException {
        if (data.length < 56) { // Minimum size: 4 + 16 + 1 + 1 + 2 + 0 + 0 + 32
            throw new IOException("Response too short: " + data.length + " bytes");
        }

        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));

        // Read fixed fields
        int version = in.readInt();
        UUID requestId = ByteBufUtil.readUuid(in);
        boolean ok = in.readBoolean();
        byte reasonCode = in.readByte();

        // Read reason text
        int reasonTextLen = in.readUnsignedShort();
        String reasonText = "";
        if (reasonTextLen > 0) {
            byte[] reasonBytes = new byte[reasonTextLen];
            in.readFully(reasonBytes);
            reasonText = new String(reasonBytes, StandardCharsets.UTF_8);
        }

        // Read payload
        int payloadLen = in.readUnsignedShort();
        String worldName = null;
        double x = 0, y = 0, z = 0;
        float yaw = 0, pitch = 0;

        if (payloadLen > 0) {
            // Read location payload
            int worldNameLen = in.readUnsignedShort();
            if (worldNameLen > 0) {
                byte[] worldBytes = new byte[worldNameLen];
                in.readFully(worldBytes);
                worldName = new String(worldBytes, StandardCharsets.UTF_8);
            }
            x = in.readDouble();
            y = in.readDouble();
            z = in.readDouble();
            yaw = in.readFloat();
            pitch = in.readFloat();
        }

        // Read signature (last 32 bytes)
        byte[] signature = new byte[HmacSigner.SIGNATURE_SIZE];
        in.readFully(signature);

        // Verify signature
        int signedDataLen = data.length - HmacSigner.SIGNATURE_SIZE;
        byte[] signedData = new byte[signedDataLen];
        System.arraycopy(data, 0, signedData, 0, signedDataLen);

        if (!signer.verify(signedData, signature)) {
            throw new IOException("Invalid signature");
        }

        // Build response
        if (ok) {
            if (worldName != null) {
                return TeleportResponse.successWithLocation(version, requestId,
                        worldName, x, y, z, yaw, pitch, signature);
            }
            return TeleportResponse.success(version, requestId, signature);
        }
        return TeleportResponse.failure(version, requestId, reasonCode, reasonText, signature);
    }

    /**
     * Validate timestamp is within acceptable window
     * @param timestampMs the timestamp to validate
     * @param windowMs the allowed window in milliseconds
     * @return true if timestamp is valid
     */
    public static boolean validateTimestamp(long timestampMs, long windowMs) {
        long now = System.currentTimeMillis();
        long diff = Math.abs(now - timestampMs);
        return diff <= windowMs;
    }

    /**
     * Get the signer for direct use
     */
    public HmacSigner getSigner() {
        return signer;
    }
}
