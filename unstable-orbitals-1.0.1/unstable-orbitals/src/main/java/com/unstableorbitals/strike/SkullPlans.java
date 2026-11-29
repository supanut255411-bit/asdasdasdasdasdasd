package com.unstableorbitals.strike;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.util.Heights;
import com.unstableorbitals.util.Placement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Charged (blue, "dangerous") wither skull plans: wither nuke and wither stab. */
public final class SkullPlans {
    private SkullPlans() {}

    /** Spawns one charged wither skull flying along {@code velocity}. */
    public static boolean spawnSkull(ServerLevel level, ServerPlayer owner, double x, double y, double z, Vec3 velocity) {
        var skull = EntityType.WITHER_SKULL.create(level, EntitySpawnReason.COMMAND);
        if (skull == null) {
            return false;
        }
        skull.setPos(x, y, z);
        skull.setOwner(owner);
        skull.setDangerous(true);
        skull.setDeltaMovement(velocity);
        return level.addFreshEntity(skull);
    }

    public static SpawnPlan nuke(StrikeContext ctx, int rings) {
        double y = Math.min(Heights.max(ctx.level()) - 2.0, ctx.target().y + OrbitalConfig.get().nukeHeight);
        List<Vec3> positions = new ArrayList<>();
        positions.add(new Vec3(ctx.target().x, y, ctx.target().z));
        positions.addAll(Geometry.nukeRings(ctx.target().x, y, ctx.target().z, rings));
        return new SkullPlan(ctx, positions, new Vec3(0.0, -1.5, 0.0), rings * 3 + 4);
    }

    /** grid x grid skulls, 2 blocks apart, falling from the dimension's max build height. */
    public static SpawnPlan stab(StrikeContext ctx, int grid) {
        int g = Math.max(1, grid);
        double y = Heights.max(ctx.level()) - 1.0;
        double baseX = Mth.floor(ctx.target().x) + 0.5;
        double baseZ = Mth.floor(ctx.target().z) + 0.5;
        List<Vec3> positions = new ArrayList<>(g * g);
        for (int ix = 0; ix < g; ix++) {
            for (int iz = 0; iz < g; iz++) {
                positions.add(new Vec3(baseX + (ix - (g - 1) / 2.0) * 2.0, y, baseZ + (iz - (g - 1) / 2.0) * 2.0));
            }
        }
        return new SkullPlan(ctx, positions, new Vec3(0.0, -3.0, 0.0), g + 4);
    }

    /** Spawn height of one wither-cannon wave. */
    public static double waveY(ServerLevel level, double targetY) {
        return Math.min(Heights.max(level) - 1.0, targetY + Defaults.WITHER_WAVE_HEIGHT);
    }

    private static final class SkullPlan implements SpawnPlan {
        private final StrikeContext ctx;
        private final List<Vec3> positions;
        private final Vec3 velocity;
        private final int radius;

        SkullPlan(StrikeContext ctx, List<Vec3> positions, Vec3 velocity, int radius) {
            this.ctx = ctx;
            this.positions = positions;
            this.velocity = velocity;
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
        public boolean cancelOnOwnerDisconnect() {
            // Skulls are discarded by vanilla once their owner entity is gone.
            return true;
        }

        @Override
        public boolean spawn(int index, long now) {
            Vec3 p = positions.get(index);
            if (!Placement.loaded(ctx.level(), p.x, p.z)) {
                return false;
            }
            ServerPlayer owner = ctx.owner();
            if (owner == null) {
                return true;
            }
            spawnSkull(ctx.level(), owner, p.x, p.y, p.z, velocity);
            return true;
        }
    }
}
