package com.unstableorbitals.scheduler;

import java.util.UUID;

/** A multi-tick piece of work driven by the {@link Scheduler}. Runs on the server thread only. */
public interface Job {
    /**
     * Called once per server tick (END_SERVER_TICK).
     *
     * @param now the scheduler tick counter
     * @return true when the job is finished and must be removed
     */
    boolean tick(long now);

    /** Called when the job is cancelled (server stop, owner disconnect). Must release resources. */
    default void cancel() {}

    /** The player that started this job, or null. */
    default UUID ownerId() {
        return null;
    }

    /** Whether the job should be cancelled when its owner leaves the server. */
    default boolean cancelOnOwnerDisconnect() {
        return false;
    }
}
