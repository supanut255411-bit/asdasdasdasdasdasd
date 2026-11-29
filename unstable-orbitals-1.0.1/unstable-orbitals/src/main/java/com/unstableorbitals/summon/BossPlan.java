package com.unstableorbitals.summon;

import com.unstableorbitals.core.Log;
import com.unstableorbitals.scheduler.Job;
import com.unstableorbitals.scheduler.Scheduler;
import com.unstableorbitals.strike.SpawnPlan;
import com.unstableorbitals.strike.StrikeContext;
import com.unstableorbitals.util.Placement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.UUID;

/**
 * Boss cannon: spawns a Warden, a fully formed Wither or a Creaking at the target.
 * Wither and Warden get NO owner (vanilla has no way to tame them), which the rod lore warns about.
 * As a best effort a spawned Wither is stopped from targeting its summoner.
 */
public final class BossPlan implements SpawnPlan {
    private final StrikeContext ctx;
    private final String boss;

    public BossPlan(StrikeContext ctx, String boss) {
        this.ctx = ctx;
        this.boss = boss == null ? "warden" : boss;
    }

    @Override
    public int total() {
        return 1;
    }

    @Override
    public int radiusBlocks() {
        return 6;
    }

    @Override
    public boolean spawn(int index, long now) {
        ServerLevel level = ctx.level();
        double x = ctx.target().x;
        double z = ctx.target().z;
        if (!Placement.loaded(level, x, z)) {
            return false;
        }
        double y = Placement.groundY(level, x, ctx.target().y, z);

        Entity entity;
        switch (boss) {
            case "wither" -> entity = EntityType.WITHER.create(level, EntitySpawnReason.COMMAND);
            case "creaking" -> entity = EntityType.CREAKING.create(level, EntitySpawnReason.COMMAND);
            default -> entity = EntityType.WARDEN.create(level, EntitySpawnReason.COMMAND);
        }
        if (entity == null) {
            Log.warn("Could not create boss '{}'", boss);
            return true;
        }
        entity.setPos(x, y, z);
        // A Wither is "fully formed" simply because we never call makeInvulnerable(): no spawn animation.
        if (entity instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        level.addFreshEntity(entity);

        if (boss.equals("wither") && entity instanceof LivingEntity living) {
            Scheduler.addJob(new TargetGuard(living, ctx.ownerId()));
        }
        return true;
    }

    /** Clears the Wither's main target whenever it is the summoner. Ends when the boss is gone or after 10 minutes. */
    private static final class TargetGuard implements Job {
        private final LivingEntity boss;
        private final UUID ownerId;
        private int age = 0;

        TargetGuard(LivingEntity boss, UUID ownerId) {
            this.boss = boss;
            this.ownerId = ownerId;
        }

        @Override
        public boolean tick(long now) {
            age++;
            if (boss.isRemoved() || !boss.isAlive() || age > 12_000) {
                return true;
            }
            if (age % 5 == 0 && boss instanceof Mob mob) {
                LivingEntity target = mob.getTarget();
                if (target != null && target.getUUID().equals(ownerId)) {
                    mob.setTarget(null);
                }
            }
            return false;
        }
    }
}
