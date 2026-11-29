package com.unstableorbitals.strike;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.core.Log;
import com.unstableorbitals.scheduler.Job;
import com.unstableorbitals.scheduler.Scheduler;
import com.unstableorbitals.util.Fx;
import com.unstableorbitals.util.Placement;
import net.minecraft.core.BlockPos;

import java.util.UUID;

/**
 * A strike in progress: force-loads chunks, plays the warning phase, then spawns the plan's
 * elements inside the shared per-tick budget, and finally releases the chunks.
 */
public final class StrikeJob implements Job {
    private static final int MAX_STALL_TICKS = 100;

    private final StrikeContext ctx;
    private final SpawnPlan plan;
    private final ChunkLoader.Handle chunks;
    private final int warningTicks;

    private long startTick = -1L;
    private boolean started = false;
    private int next = 0;
    private int stall = 0;
    private boolean finished = false;

    public StrikeJob(StrikeContext ctx, SpawnPlan plan) {
        this.ctx = ctx;
        this.plan = plan;
        this.warningTicks = OrbitalConfig.get().warningTicks;
        this.chunks = ChunkLoader.acquire(ctx.level(), BlockPos.containing(ctx.target().x, ctx.target().y, ctx.target().z),
                plan.radiusBlocks());
    }

    @Override
    public boolean tick(long now) {
        if (finished) {
            return true;
        }
        if (startTick < 0) {
            startTick = now;
            if (warningTicks > 0) {
                Fx.warningStart(ctx.level(), ctx.target());
            }
        }
        long elapsed = now - startTick;

        if (!started) {
            if (elapsed < warningTicks) {
                Fx.warningRing(ctx.level(), ctx.target(), plan.warningRadius(), elapsed);
                return false;
            }
            boolean centerLoaded = Placement.loaded(ctx.level(), ctx.target().x, ctx.target().z);
            if (!centerLoaded && elapsed < warningTicks + Defaults.MAX_CHUNK_WAIT_TICKS) {
                return false;
            }
            started = true;
            plan.onStart(now);
        }

        int total = plan.total();
        int want = Math.min(total - next, plan.maxPerTick());
        int granted = Scheduler.claim(want);
        for (int i = 0; i < granted; i++) {
            boolean ok;
            try {
                ok = plan.spawn(next, now);
            } catch (Throwable t) {
                Log.error("Strike element " + next + " failed and was skipped", t);
                ok = true;
            }
            if (ok) {
                next++;
                stall = 0;
            } else {
                stall++;
                if (stall > MAX_STALL_TICKS) {
                    next++;
                    stall = 0;
                }
                break;
            }
        }

        if (next >= total) {
            finish(true);
            return true;
        }
        return false;
    }

    private void finish(boolean completed) {
        if (finished) {
            return;
        }
        finished = true;
        if (completed) {
            try {
                plan.onComplete();
            } catch (Throwable t) {
                Log.error("Strike completion hook failed", t);
            }
        }
        chunks.release();
    }

    @Override
    public void cancel() {
        finish(false);
    }

    @Override
    public UUID ownerId() {
        return ctx.ownerId();
    }

    @Override
    public boolean cancelOnOwnerDisconnect() {
        return plan.cancelOnOwnerDisconnect();
    }
}
