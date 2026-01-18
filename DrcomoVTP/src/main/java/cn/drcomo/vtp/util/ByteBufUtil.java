package cn.drcomo.vtp.util;

import java.io.DataInput;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.UUID;

/**
 * Utility methods for byte buffer operations
 */
public final class ByteBufUtil {

    private ByteBufUtil() {
        // Utility class
    }

    /**
     * Write a UUID to a ByteBuffer (16 bytes)
     * @param buffer the buffer to write to
     * @param uuid the UUID to write
     */
    public static void putUuid(ByteBuffer buffer, UUID uuid) {
        buffer.putLong(uuid.getMostSignificantBits());
        buffer.putLong(uuid.getLeastSignificantBits());
    }

    /**
     * Read a UUID from a ByteBuffer (16 bytes)
     * @param buffer the buffer to read from
     * @return the UUID
     */
    public static UUID getUuid(ByteBuffer buffer) {
        long mostSig = buffer.getLong();
        long leastSig = buffer.getLong();
        return new UUID(mostSig, leastSig);
    }

    /**
     * Read a UUID from a DataInputStream (16 bytes)
     * @param in the input stream to read from
     * @return the UUID
     */
    public static UUID readUuid(DataInputStream in) throws IOException {
        long mostSig = in.readLong();
        long leastSig = in.readLong();
        return new UUID(mostSig, leastSig);
    }

    /**
     * Read a UUID from a DataInput (16 bytes)
     * @param in the input to read from
     * @return the UUID
     */
    public static UUID readUuid(DataInput in) throws IOException {
        long mostSig = in.readLong();
        long leastSig = in.readLong();
        return new UUID(mostSig, leastSig);
    }

    /**
     * Convert a byte array to hex string
     * @param bytes the bytes to convert
     * @return hex string representation
     */
    public static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    /**
     * Convert a hex string to byte array
     * @param hex the hex string
     * @return byte array
     */
    public static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }
}
