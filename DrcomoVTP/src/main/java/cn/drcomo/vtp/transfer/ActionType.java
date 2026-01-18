package cn.drcomo.vtp.transfer;

/**
 * Enum representing the type of action to perform
 * Maps to protocol action byte values
 */
public enum ActionType {
    /**
     * Teleport admin to target player (action byte: 0)
     */
    TP_ADMIN_TO_TARGET((byte) 0),

    /**
     * Summon target player to admin (action byte: 1)
     */
    SUMMON_TARGET_TO_ADMIN((byte) 1),

    /**
     * Query target player location (action byte: 2)
     */
    QUERY_TARGET_LOCATION((byte) 2);

    private final byte actionByte;

    ActionType(byte actionByte) {
        this.actionByte = actionByte;
    }

    public byte getActionByte() {
        return actionByte;
    }

    /**
     * Get ActionType from byte value
     * @param actionByte the action byte
     * @return corresponding ActionType or null if invalid
     */
    public static ActionType fromByte(byte actionByte) {
        return switch (actionByte) {
            case 0 -> TP_ADMIN_TO_TARGET;
            case 1 -> SUMMON_TARGET_TO_ADMIN;
            case 2 -> QUERY_TARGET_LOCATION;
            default -> null;
        };
    }
}
