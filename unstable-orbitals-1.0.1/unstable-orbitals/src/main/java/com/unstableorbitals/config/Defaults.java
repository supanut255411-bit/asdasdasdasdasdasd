package com.unstableorbitals.config;

/**
 * Default per-rod values and fixed tuning constants that are not part of the JSON config.
 * Per-rod values are the defaults used by /osc give when the argument is omitted.
 */
public final class Defaults {
    private Defaults() {}

    // ---- per-rod defaults and hard limits (limits that have no config key) ----
    public static final int STAB_WIDTH = 1;
    /** DRILL stab: TNT launched per column (one per tick per column). */
    public static final int STAB_DRILL_TNT_PER_COLUMN = 200;
    /** DRILL stab: a column stops after this many consecutive TNT that did not get any deeper (obsidian, water, bedrock). */
    public static final int STAB_DRILL_STALL_LIMIT = 8;
    public static final int NUKE_RINGS = 10;
    public static final int CHAOS_SIZE = 8;

    public static final int WITHER_DELAY = 60;
    public static final int WITHER_MIN_DELAY = 5;
    public static final int WITHER_RANGE = 20;
    public static final int WITHER_MAX_RANGE = 64;
    public static final int WITHER_SKULLS_PER_WAVE = 24;
    public static final int WITHER_NUKE_RINGS = 6;
    public static final int WITHER_STAB_GRID = 5;
    public static final int WITHER_STAB_MAX_GRID = 15;

    public static final int RAILGUN_ARROWS = 40;
    public static final double RAILGUN_SPEED = 6.0;
    public static final double RAILGUN_MAX_SPEED = 20.0;
    public static final double RAILGUN_SPREAD = 3.0;
    public static final double RAILGUN_MAX_SPREAD = 32.0;
    public static final int RAILGUN_WIDE_ARROWS = 60;
    public static final double RAILGUN_WIDE_SPACING = 1.0;
    public static final double RAILGUN_WIDE_MAX_SPACING = 8.0;
    public static final int RAILGUN_AERIAL_GRID = 8;
    public static final int RAILGUN_AERIAL_MAX_GRID = 40;

    public static final int WOLF_COUNT = 50;
    public static final int GOLEM_COUNT = 20;

    public static final int THORNS_SECONDS = 10;
    public static final int THORNS_MAX_SECONDS = 300;
    public static final double THORNS_DAMAGE = 2.0;
    public static final double THORNS_MAX_DAMAGE = 100.0;

    // ---- geometry / timing constants ----
    /** Radius (blocks) of the solid TNT sphere in the middle of a nuke. */
    public static final double NUKE_CLUSTER_RADIUS = 3.9;
    /** Nuke rings: radius of ring 1, distance between rings (ring 10 is at radius 51). */
    public static final double NUKE_FIRST_RING_RADIUS = 6.0;
    public static final double NUKE_RING_SPACING = 5.0;
    /** Nuke rings: TNT per block of ring radius (ring count = max(8, round(radius * this))). */
    public static final double NUKE_TNT_PER_RING_RADIUS = 2.66;
    /** Nuke rings: ring TNT are launched from this fraction of their final radius and drift out the rest of the way. */
    public static final double NUKE_LAUNCH_START_FRACTION = 0.2;
    /** Largest nuke ring radius that is always inside the force-loaded chunks (5 chunk radius = 80 blocks). */
    public static final double NUKE_MAX_RING_RADIUS = 76.0;
    public static final int CHAOS_DROP_HEIGHT = 48;
    public static final int RAILGUN_HEIGHT = 40;
    public static final int RAILGUN_AERIAL_HEIGHT = 60;
    public static final int WITHER_WAVE_HEIGHT = 40;
    public static final int WOLVES_PER_TICK = 25;
    /** How long a strike waits for its chunks to load before it fires anyway. */
    public static final int MAX_CHUNK_WAIT_TICKS = 100;
    /** Rod debounce, in ticks. */
    public static final int DEBOUNCE_TICKS = 5;
}
