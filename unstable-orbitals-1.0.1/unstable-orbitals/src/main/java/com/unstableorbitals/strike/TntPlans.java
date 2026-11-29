package com.unstableorbitals.strike;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.core.Log;
import com.unstableorbitals.util.Heights;
import com.unstableorbitals.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * TNT cannons: stab, nuke, chaos cube. Every TNT of a strike gets a fuse of (detonationTick - now),
 * so the whole strike detonates on the same tick no matter when each TNT was spawned. If more than
 * "maxExplosionsPerTick" TNT would explode at once, batch k detonates at base + k.
 */
public final class TntPlans {
    private TntPlans() {}

    public static SpawnPlan stab(StrikeContext ctx, int width) {
        if (OrbitalConfig.get().stabMode == OrbitalConfig.StabMode.DRILL) {
            return new DrillPlan(ctx, Math.max(1, width));
        }
        return stabColumn(ctx, Math.max(1, width));
    }

    /** COLUMN mode: a full-height static column of TNT, all detonating on the same tick. */
    private static SpawnPlan stabColumn(StrikeContext ctx, int width) {
        int w = Math.max(1, width);
        int minY = Heights.min(ctx.level());
        int maxY = Heights.max(ctx.level());
        double baseX = Mth.floor(ctx.target().x) + 0.5;
        double baseZ = Mth.floor(ctx.target().z) + 0.5;
        List<Vec3> positions = new ArrayList<>(w * w * (maxY - minY + 1));
        for (int ix = 0; ix < w; ix++) {
            for (int iz = 0; iz < w; iz++) {
                double x = baseX + (ix - (w - 1) / 2.0);
                double z = baseZ + (iz - (w - 1) / 2.0);
                for (int y = minY; y <= maxY; y++) {
                    positions.add(new Vec3(x, y, z));
                }
            }
        }
        // The column must stay a column: no gravity.
        return new TntPlan(ctx, positions, true, w / 2 + 4);
    }

    /**
     * Nuke shot: centre sphere plus rings that open up by themselves while the TNT falls, see {@link NukePlan}.
     * Rings beyond what the force-loaded chunks cover are clamped (the TNT would freeze in unloaded chunks).
     */
    public static SpawnPlan nuke(StrikeContext ctx, int rings) {
        int max = NukeLayout.maxRings();
        int used = Math.max(1, rings);
        if (used > max) {
            Log.warn("Nuke with {} rings is wider than the loaded chunks, using {} rings", used, max);
            used = max;
        }
        return new NukePlan(ctx, used);
    }

    public static SpawnPlan chaos(StrikeContext ctx, int size) {
        int s = Math.max(1, size);
        double top = Math.min(Heights.max(ctx.level()) - 1.0, ctx.target().y + Defaults.CHAOS_DROP_HEIGHT + s);
        double baseY = top - s;
        double baseX = ctx.target().x - s / 2.0 + 0.5;
        double baseZ = ctx.target().z - s / 2.0 + 0.5;
        List<Vec3> positions = new ArrayList<>(s * s * s);
        for (int ix = 0; ix < s; ix++) {
            for (int iy = 0; iy < s; iy++) {
                for (int iz = 0; iz < s; iz++) {
                    positions.add(new Vec3(baseX + ix, baseY + iy, baseZ + iz));
                }
            }
        }
        return new TntPlan(ctx, positions, false, s / 2 + 4);
    }

    /**
     * DRILL mode: for every column of the width x width grid one TNT is launched per tick, straight onto the
     * current bottom of the hole, with a 1 tick fuse. Each blast therefore happens one block-crater deeper
     * than the previous one, so the stream digs a shaft extremely fast (about 2-3 blocks per tick through
     * dirt and stone). Vanilla blast rules still apply: obsidian and water absorb the blasts, so a column
     * that stops getting deeper gives up after a few TNT.
     */
    private static final class DrillPlan implements SpawnPlan {
        private final StrikeContext ctx;
        private final int columns;
        private final double[] xs;
        private final double[] zs;
        private final int[] lastY;
        private final int[] stalled;
        private final int width;
        private boolean allStalled = false;

        DrillPlan(StrikeContext ctx, int width) {
            this.ctx = ctx;
            this.width = width;
            this.columns = width * width;
            this.xs = new double[columns];
            this.zs = new double[columns];
            this.lastY = new int[columns];
            this.stalled = new int[columns];
            double baseX = Mth.floor(ctx.target().x) + 0.5;
            double baseZ = Mth.floor(ctx.target().z) + 0.5;
            for (int ix = 0; ix < width; ix++) {
                for (int iz = 0; iz < width; iz++) {
                    int c = ix * width + iz;
                    xs[c] = baseX + (ix - (width - 1) / 2.0);
                    zs[c] = baseZ + (iz - (width - 1) / 2.0);
                    lastY[c] = Integer.MIN_VALUE;
                }
            }
        }

        @Override
        public int total() {
            return allStalled ? 0 : columns * Defaults.STAB_DRILL_TNT_PER_COLUMN;
        }

        /** One "step" (one TNT per column) per tick keeps every blast one crater below the previous one. */
        @Override
        public int maxPerTick() {
            return columns;
        }

        @Override
        public int radiusBlocks() {
            return width / 2 + 4;
        }

        @Override
        public boolean spawn(int index, long now) {
            int c = index % columns;
            if (stalled[c] >= Defaults.STAB_DRILL_STALL_LIMIT) {
                return true;
            }
            ServerLevel level = ctx.level();
            double x = xs[c];
            double z = zs[c];
            if (!Placement.loaded(level, x, z)) {
                return false;
            }

            int minY = Heights.min(level);
            int y = lastY[c] == Integer.MIN_VALUE ? Mth.floor(ctx.target().y) : lastY[c];
            y = Math.min(y, Heights.max(level) - 1);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int bx = Mth.floor(x);
            int bz = Mth.floor(z);
            // Sink to the current bottom of the shaft (air and water have no collision, the TNT stops on the first solid block).
            while (y > minY + 1) {
                pos.set(bx, y - 1, bz);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                    break;
                }
                y--;
            }

            if (y == lastY[c]) {
                stalled[c]++;
                if (stalled[c] >= Defaults.STAB_DRILL_STALL_LIMIT) {
                    refreshAllStalled();
                }
            } else {
                stalled[c] = 0;
            }
            lastY[c] = y;

            PrimedTnt tnt = new PrimedTnt(level, x, y, z, ctx.owner());
            tnt.setDeltaMovement(Vec3.ZERO);
            tnt.setFuse(1);
            level.addFreshEntity(tnt);
            return true;
        }

        private void refreshAllStalled() {
            for (int i = 0; i < columns; i++) {
                if (stalled[i] < Defaults.STAB_DRILL_STALL_LIMIT) {
                    return;
                }
            }
            allStalled = true;
        }
    }

    private static final class TntPlan implements SpawnPlan {
        private final StrikeContext ctx;
        private final List<Vec3> positions;
        private final boolean noGravity;
        private final int radius;
        private long baseDetonation;

        TntPlan(StrikeContext ctx, List<Vec3> positions, boolean noGravity, int radius) {
            this.ctx = ctx;
            this.positions = positions;
            this.noGravity = noGravity;
            this.radius = radius;
        }

        @Override
        public int total() {
            return positions.size();
        }

        @Override
        public int radiusBlocks() {
            return radius;
        }

        @Override
        public void onStart(long now) {
            OrbitalConfig cfg = OrbitalConfig.get();
            long spawnTicks = (long) Math.ceil(positions.size() / (double) Math.max(1, cfg.maxEntitiesSpawnedPerTick));
            // Everything must be spawned before the first TNT is due, so wait for the slower of the two.
            baseDetonation = now + Math.max((long) cfg.tntFuseTicks, spawnTicks + 2L);
        }

        @Override
        public boolean spawn(int index, long now) {
            Vec3 p = positions.get(index);
            if (!Placement.loaded(ctx.level(), p.x, p.z)) {
                return false;
            }
            OrbitalConfig cfg = OrbitalConfig.get();
            long detonation = baseDetonation + index / Math.max(1, cfg.maxExplosionsPerTick);
            int fuse = (int) Math.max(1L, detonation - now);

            ServerPlayer owner = ctx.owner();
            PrimedTnt tnt = new PrimedTnt(ctx.level(), p.x, p.y, p.z, owner);
            tnt.setDeltaMovement(Vec3.ZERO);
            tnt.setFuse(fuse);
            if (noGravity) {
                tnt.setNoGravity(true);
            }
            ctx.level().addFreshEntity(tnt);
            return true;
        }
    }
}
