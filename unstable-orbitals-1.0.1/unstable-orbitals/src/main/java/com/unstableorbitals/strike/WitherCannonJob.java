package com.unstableorbitals.strike;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.rod.RodInventory;
import com.unstableorbitals.scheduler.Job;
import com.unstableorbitals.scheduler.Scheduler;
import com.unstableorbitals.util.Fx;
import com.unstableorbitals.util.Placement;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The wither cannon: repeating waves of charged wither skulls over the target until the rod is
 * used again, "witherMaxWaves" is reached, the owner leaves, or the server stops.
 *
 * <p>The rod is NOT consumed when it fires; it is consumed (unless infinite) when the cannon stops.
 */
public final class WitherCannonJob implements Job {
    private static final Map<UUID, WitherCannonJob> ACTIVE = new HashMap<>();

    private final StrikeContext ctx;
    private final UUID rodId;
    private final boolean infinite;
    private final int delay;
    private final int range;
    private final ChunkLoader.Handle chunks;

    private int wave = 0;
    private long nextWave = -1L;
    private int pendingSkulls = 0;
    private boolean finished = false;

    private WitherCannonJob(StrikeContext ctx, int delay, int range) {
        this.ctx = ctx;
        this.rodId = ctx.rod().rodId();
        this.infinite = ctx.rod().infinite();
        this.delay = Math.max(Defaults.WITHER_MIN_DELAY, delay);
        this.range = Math.max(1, range);
        this.chunks = ChunkLoader.acquire(ctx.level(),
                BlockPos.containing(ctx.target().x, ctx.target().y, ctx.target().z), this.range + 4);
    }

    public static WitherCannonJob start(StrikeContext ctx, int delay, int range) {
        WitherCannonJob existing = ACTIVE.get(ctx.rod().rodId());
        if (existing != null) {
            return existing;
        }
        WitherCannonJob job = new WitherCannonJob(ctx, delay, range);
        ACTIVE.put(job.rodId, job);
        Scheduler.addJob(job);
        return job;
    }

    public static WitherCannonJob get(UUID rodId) {
        return ACTIVE.get(rodId);
    }

    /** Stops the cannon (the rod was used again, or max waves reached) and consumes the rod unless infinite. */
    public void stop(String message) {
        if (finished) {
            return;
        }
        finish();
        ServerPlayer owner = ctx.owner();
        if (owner != null) {
            Fx.actionBar(owner, message, ChatFormatting.LIGHT_PURPLE);
        }
        if (!infinite) {
            RodInventory.consume(ctx.server(), ctx.ownerId(), rodId);
        }
    }

    private void finish() {
        finished = true;
        ACTIVE.remove(rodId);
        chunks.release();
    }

    @Override
    public boolean tick(long now) {
        if (finished) {
            return true;
        }
        if (ctx.owner() == null) {
            // Owner is gone: stop without consuming the rod.
            finish();
            return true;
        }
        if (nextWave < 0) {
            nextWave = now + Math.max(0, OrbitalConfig.get().warningTicks);
            Fx.warningStart(ctx.level(), ctx.target());
        }
        if (pendingSkulls == 0) {
            if (now < nextWave) {
                if (wave == 0) {
                    // Warning ring only before the very first wave.
                    Fx.warningRing(ctx.level(), ctx.target(), Math.min(range, 24), now);
                }
                return false;
            }
            if (wave >= OrbitalConfig.get().witherMaxWaves) {
                stop("Wither cannon finished (" + wave + " waves).");
                return true;
            }
            wave++;
            pendingSkulls = Defaults.WITHER_SKULLS_PER_WAVE;
            nextWave = now + delay;
        }
        spawnPending();
        return false;
    }

    private void spawnPending() {
        ServerLevel level = ctx.level();
        ServerPlayer owner = ctx.owner();
        if (owner == null) {
            pendingSkulls = 0;
            return;
        }
        int granted = Scheduler.claim(pendingSkulls);
        RandomSource random = level.getRandom();
        double y = SkullPlans.waveY(level, ctx.target().y);
        for (int i = 0; i < granted; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double r = range * Math.sqrt(random.nextDouble());
            double x = ctx.target().x + Math.cos(angle) * r;
            double z = ctx.target().z + Math.sin(angle) * r;
            // Skip skulls over unloaded chunks instead of letting vanilla discard them.
            if (Placement.loaded(level, x, z)) {
                SkullPlans.spawnSkull(level, owner, x, y, z, new Vec3(0.0, -1.5, 0.0));
            }
            pendingSkulls--;
        }
    }

    @Override
    public void cancel() {
        if (!finished) {
            finish();
        }
    }

    @Override
    public UUID ownerId() {
        return ctx.ownerId();
    }

    @Override
    public boolean cancelOnOwnerDisconnect() {
        return true;
    }
}
