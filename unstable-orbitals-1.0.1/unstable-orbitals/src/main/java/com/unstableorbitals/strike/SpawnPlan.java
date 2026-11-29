package com.unstableorbitals.strike;

/**
 * What a strike spawns. A {@link StrikeJob} walks the plan element by element inside the shared
 * per-tick spawn budget.
 */
public interface SpawnPlan {
    /** Number of elements (TNT, skulls, arrows, mobs...). */
    int total();

    /**
     * Spawns element {@code index}. Called in order, at most once per index unless it returns false.
     *
     * @param now scheduler tick counter
     * @return false to retry the same element next tick (for example because its chunk is not loaded yet)
     */
    boolean spawn(int index, long now);

    /** Called once when the warning phase is over, before the first spawn. */
    default void onStart(long now) {}

    /** Called once after the last element was spawned. */
    default void onComplete() {}

    /** Extra cap on spawns per tick (on top of the global budget). */
    default int maxPerTick() {
        return Integer.MAX_VALUE;
    }

    /** Radius in blocks around the target whose chunks must be force-loaded. */
    default int radiusBlocks() {
        return 8;
    }

    /** Radius of the particle ring shown during the warning phase. */
    default double warningRadius() {
        return Math.min(radiusBlocks(), 24);
    }

    /** True for plans that need their owner online (wolves, golems...). */
    default boolean cancelOnOwnerDisconnect() {
        return false;
    }
}
