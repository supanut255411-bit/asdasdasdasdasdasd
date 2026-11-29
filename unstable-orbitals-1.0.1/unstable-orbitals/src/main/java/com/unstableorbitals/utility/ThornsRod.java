package com.unstableorbitals.utility;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.rod.RodData;
import com.unstableorbitals.rod.Target;
import com.unstableorbitals.scheduler.Job;
import com.unstableorbitals.scheduler.Scheduler;
import com.unstableorbitals.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.UUID;

/** Thorns rod: a hooked LIVING entity takes thorns damage every 10 ticks for N seconds, attributed to the owner. */
public final class ThornsRod {
    private static final int INTERVAL = 10;

    private ThornsRod() {}

    public static boolean fire(ServerPlayer user, Target target, RodData rod) {
        if (!(target.entity() instanceof LivingEntity living) || !living.isAlive()) {
            Fx.actionBar(user, "Thorns rod: no living entity hooked.", ChatFormatting.RED);
            return false;
        }
        int seconds = Math.max(1, Math.min(Defaults.THORNS_MAX_SECONDS, rod.getInt("seconds", Defaults.THORNS_SECONDS)));
        double damage = Math.max(0.0, Math.min(Defaults.THORNS_MAX_DAMAGE, rod.getDouble("damage", Defaults.THORNS_DAMAGE)));
        Scheduler.addJob(new ThornsJob(target.level(), living.getUUID(), user.getUUID(), (seconds * 20) / INTERVAL, (float) damage));
        Fx.actionBar(user, "Thorns: " + damage + " damage every 0.5 s for " + seconds + " s", ChatFormatting.GREEN);
        return true;
    }

    private static final class ThornsJob implements Job {
        private final ServerLevel level;
        private final UUID victimId;
        private final UUID ownerId;
        private final float damage;
        private int hitsLeft;
        private int wait = 0;

        ThornsJob(ServerLevel level, UUID victimId, UUID ownerId, int hits, float damage) {
            this.level = level;
            this.victimId = victimId;
            this.ownerId = ownerId;
            this.hitsLeft = Math.max(1, hits);
            this.damage = damage;
        }

        @Override
        public boolean tick(long now) {
            if (wait-- > 0) {
                return false;
            }
            wait = INTERVAL - 1;
            Entity entity = level.getEntity(victimId);
            if (!(entity instanceof LivingEntity victim) || !victim.isAlive()) {
                return true;
            }
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
            DamageSource source = owner != null ? level.damageSources().thorns(owner) : level.damageSources().generic();
            victim.hurtServer(level, source, damage);
            Fx.particle(level, ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 8, 0.3, 0.1);
            hitsLeft--;
            return hitsLeft <= 0;
        }

        @Override
        public UUID ownerId() {
            return ownerId;
        }

        @Override
        public boolean cancelOnOwnerDisconnect() {
            return true;
        }
    }
}
