package com.unstableorbitals.strike;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.util.Heights;
import com.unstableorbitals.util.Placement;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

/**
 * The nuke shot. The rings are not placed as rings: every ring TNT is launched from near the centre line with a
 * horizontal velocity, gravity pulls it down and air drag slows it, and the velocity is chosen so that it arrives
 * on its ring radius at ground level on the tick it detonates.
 *
 * <p>Because spawning is spread over several ticks (shared spawn budget), each TNT gets its own flight time
 * {@code detonation - spawnTick}. Its start height and launch velocity are computed from that flight time (see
 * {@link Flight}), so a TNT spawned later simply starts lower and ends up at exactly the same place as one spawned
 * earlier. Without this, TNT spawned late (the outer rings) would still be high in the air when it explodes.
 */
final class NukePlan implements SpawnPlan {
    private final StrikeContext ctx;
    private final NukeLayout layout;
    private final int radius;

    private long baseDetonation;
    private int minFlight = 1;
    private int maxFlight = 1;

    NukePlan(StrikeContext ctx, int rings) {
        this.ctx = ctx;
        this.layout = NukeLayout.build(rings);
        this.radius = (int) Math.ceil(layout.maxRadius()) + 4;
    }

    @Override
    public int total() {
        return layout.size();
    }

    @Override
    public int radiusBlocks() {
        return radius;
    }

    @Override
    public void onStart(long now) {
        OrbitalConfig cfg = OrbitalConfig.get();
        double ty = ctx.target().y;
        // The highest start the dimension allows (the sphere reaches up to its radius above the landing height).
        double room = Heights.max(ctx.level()) - 2.0 - ty - Math.ceil(Defaults.NUKE_CLUSTER_RADIUS);
        maxFlight = Flight.ticksToFall(Math.max(1.0, room));
        // The last TNT to spawn falls from "nukeHeight" blocks, earlier ones start higher.
        minFlight = Math.min(Flight.ticksToFall(cfg.nukeHeight), maxFlight);
        long spawnTicks = (long) Math.ceil(layout.size() / (double) Math.max(1, cfg.maxEntitiesSpawnedPerTick));
        baseDetonation = now + spawnTicks + minFlight;
    }

    @Override
    public boolean spawn(int index, long now) {
        OrbitalConfig cfg = OrbitalConfig.get();
        Vec3 target = ctx.target();

        double sx = target.x + layout.startX(index);
        double sz = target.z + layout.startZ(index);
        if (!Placement.loaded(ctx.level(), sx, sz)) {
            return false;
        }

        // Same batching rule as every other TNT plan: at most "maxExplosionsPerTick" blasts per tick.
        long detonation = baseDetonation + index / Math.max(1, cfg.maxExplosionsPerTick);
        int flight = (int) Math.max(minFlight, Math.min(maxFlight, detonation - now));

        double sy = target.y + layout.landY(index) + Flight.fall(flight);
        double scale = Flight.launchScale(flight);
        double vx = (layout.landX(index) - layout.startX(index)) * scale;
        double vz = (layout.landZ(index) - layout.startZ(index)) * scale;

        PrimedTnt tnt = new PrimedTnt(ctx.level(), sx, sy, sz, ctx.owner());
        tnt.setDeltaMovement(vx, 0.0, vz);
        tnt.setFuse(flight);
        ctx.level().addFreshEntity(tnt);
        return true;
    }
}
