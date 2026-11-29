package com.unstableorbitals.strike;

/**
 * Flight maths of a primed TNT entity (no Minecraft classes, so it can be unit tested on its own).
 *
 * <p>Vanilla {@code PrimedTnt.tick()} does, once per tick and in this order: {@code vy -= 0.04}, move by the
 * velocity, then multiply the whole velocity by 0.98. The entity explodes in the tick where its fuse reaches 0,
 * after that tick's move, so a TNT spawned with fuse {@code n} has moved exactly {@code n} times when it blows up.
 * This is what lets a plan decide <em>where</em> a TNT will be at the moment it detonates.
 */
public final class Flight {
    private Flight() {}

    public static final double GRAVITY = 0.04;
    public static final double DRAG = 0.98;

    /** Longest flight the tables cover (config caps tntFuseTicks at 600, falls never need more). */
    private static final int MAX_TICKS = 2048;

    private static final double[] FALL = new double[MAX_TICKS + 1];
    private static final double[] SPREAD = new double[MAX_TICKS + 1];

    static {
        double y = 0.0;
        double vy = 0.0;
        double reach = 0.0;
        double drag = 1.0;
        for (int n = 1; n <= MAX_TICKS; n++) {
            vy -= GRAVITY;
            y += vy;
            vy *= DRAG;
            FALL[n] = -y;
            reach += drag;
            drag *= DRAG;
            SPREAD[n] = reach;
        }
    }

    /** Blocks a primed TNT dropped from rest falls during {@code ticks} ticks. */
    public static double fall(int ticks) {
        return FALL[clamp(ticks)];
    }

    /**
     * Largest tick count whose fall does not exceed {@code height} blocks (at least 1). A TNT dropped from
     * {@code height} blocks above the ground therefore lands during tick {@code ticksToFall(height) + 1}.
     */
    public static int ticksToFall(double height) {
        int lo = 1;
        int hi = MAX_TICKS;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (FALL[mid] <= height) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    /**
     * Factor that turns a wanted horizontal displacement into the launch velocity that produces it after exactly
     * {@code ticks} ticks. Drag shrinks the speed by 2% every tick, so the total reach is {@code v0 * SPREAD[n]}
     * and {@code v0 = displacement * launchScale(n)}.
     */
    public static double launchScale(int ticks) {
        return 1.0 / SPREAD[clamp(ticks)];
    }

    private static int clamp(int ticks) {
        return Math.max(1, Math.min(MAX_TICKS, ticks));
    }
}
