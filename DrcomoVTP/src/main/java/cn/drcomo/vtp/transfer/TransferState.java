package cn.drcomo.vtp.transfer;

/**
 * Enum representing the state of a transfer operation
 * State machine: IDLE -> CONNECTING -> TELEPORTING -> DONE/FAILED
 */
public enum TransferState {
    /**
     * Initial state, no transfer in progress
     */
    IDLE,

    /**
     * Connecting to target server
     */
    CONNECTING,

    /**
     * Teleport request sent, waiting for response
     */
    TELEPORTING,

    /**
     * Transfer completed successfully
     */
    DONE,

    /**
     * Transfer failed
     */
    FAILED,

    /**
     * Transfer was cancelled
     */
    CANCELLED
}
