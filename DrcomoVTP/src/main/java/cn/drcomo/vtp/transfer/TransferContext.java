package cn.drcomo.vtp.transfer;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Context for a transfer operation
 * Holds all state for an in-progress transfer
 */
public class TransferContext {

    private final UUID requestId;
    private final ActionType actionType;
    private final Player admin;
    private final Player target;
    private final RegisteredServer originServer;
    private final long createdAt;

    private final AtomicReference<TransferState> state;
    private final CompletableFuture<TransferResult> future;

    private volatile ScheduledFuture<?> timeoutTask;
    private volatile RegisteredServer targetServer;

    public TransferContext(UUID requestId, ActionType actionType, Player admin, Player target,
                           RegisteredServer originServer) {
        this.requestId = requestId;
        this.actionType = actionType;
        this.admin = admin;
        this.target = target;
        this.originServer = originServer;
        this.createdAt = System.currentTimeMillis();
        this.state = new AtomicReference<>(TransferState.IDLE);
        this.future = new CompletableFuture<>();
    }

    /**
     * Attempt to transition to a new state
     * @param expected the expected current state
     * @param newState the new state to transition to
     * @return true if transition was successful
     */
    public boolean transitionState(TransferState expected, TransferState newState) {
        return state.compareAndSet(expected, newState);
    }

    /**
     * Force set state (for terminal states)
     * @param newState the new state
     */
    public void setState(TransferState newState) {
        state.set(newState);
    }

    /**
     * Get current state
     * @return current transfer state
     */
    public TransferState getState() {
        return state.get();
    }

    /**
     * Check if transfer is in a terminal state
     * @return true if in DONE, FAILED, or CANCELLED state
     */
    public boolean isTerminal() {
        TransferState s = state.get();
        return s == TransferState.DONE || s == TransferState.FAILED || s == TransferState.CANCELLED;
    }

    /**
     * Complete the transfer with a result
     * @param result the transfer result
     */
    public void complete(TransferResult result) {
        if (result.isSuccess()) {
            setState(TransferState.DONE);
        } else {
            setState(TransferState.FAILED);
        }
        cancelTimeout();
        future.complete(result);
    }

    /**
     * Cancel the transfer
     */
    public void cancel() {
        if (!isTerminal()) {
            setState(TransferState.CANCELLED);
            cancelTimeout();
            future.complete(TransferResult.cancelled());
        }
    }

    /**
     * Set the timeout task
     * @param task the scheduled timeout task
     */
    public void setTimeoutTask(ScheduledFuture<?> task) {
        this.timeoutTask = task;
    }

    /**
     * Get the timeout task
     * @return the scheduled timeout task, or null if not set
     */
    public ScheduledFuture<?> getTimeoutTask() {
        return timeoutTask;
    }

    /**
     * Cancel the timeout task
     */
    public void cancelTimeout() {
        ScheduledFuture<?> task = timeoutTask;
        if (task != null) {
            task.cancel(false);
            timeoutTask = null;
        }
    }

    // Getters

    public UUID getRequestId() {
        return requestId;
    }

    public ActionType getActionType() {
        return actionType;
    }

    public Player getAdmin() {
        return admin;
    }

    public Player getTarget() {
        return target;
    }

    public RegisteredServer getOriginServer() {
        return originServer;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public CompletableFuture<TransferResult> getFuture() {
        return future;
    }

    public RegisteredServer getTargetServer() {
        return targetServer;
    }

    public void setTargetServer(RegisteredServer targetServer) {
        this.targetServer = targetServer;
    }

    /**
     * Get elapsed time since creation
     * @return elapsed time in milliseconds
     */
    public long getElapsedMs() {
        return System.currentTimeMillis() - createdAt;
    }

    @Override
    public String toString() {
        return String.format("TransferContext{requestId=%s, action=%s, admin=%s, target=%s, state=%s}",
                requestId, actionType, admin.getUsername(), target.getUsername(), state.get());
    }
}
