package com.unstableorbitals.summon;

import com.unstableorbitals.strike.Geometry;
import com.unstableorbitals.strike.SpawnPlan;
import com.unstableorbitals.strike.StrikeContext;
import com.unstableorbitals.util.Placement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Iron golems in a ring formation (ring spacing 3) around the target, player-created so they never attack the owner. */
public final class GolemPlan implements SpawnPlan {
    private static final double RING_SPACING = 3.0;

    private final StrikeContext ctx;
    private final List<Vec3> spots;
    private final int radius;

    public GolemPlan(StrikeContext ctx, int count) {
        this.ctx = ctx;
        this.spots = Geometry.rings(ctx.target().x, ctx.target().y, ctx.target().z, count, RING_SPACING, GolemPlan::capacity);
        this.radius = Geometry.ringsRadius(count, RING_SPACING, GolemPlan::capacity) + 4;
    }

    private static int capacity(int ring) {
        return Math.max(6, (int) Math.round(2.0 * Math.PI * ring * RING_SPACING / 3.0));
    }

    @Override
    public int total() {
        return spots.size();
    }

    @Override
    public int maxPerTick() {
        return 10;
    }

    @Override
    public int radiusBlocks() {
        return radius;
    }

    @Override
    public boolean spawn(int index, long now) {
        ServerLevel level = ctx.level();
        Vec3 spot = spots.get(index);
        if (!Placement.loaded(level, spot.x, spot.z)) {
            return false;
        }
        double y = Placement.groundY(level, spot.x, ctx.target().y, spot.z);
        var golem = EntityType.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
        if (golem == null) {
            return true;
        }
        golem.setPos(spot.x, y, spot.z);
        golem.setYRot(level.getRandom().nextFloat() * 360.0F);
        golem.setPlayerCreated(true);
        golem.setPersistenceRequired();
        level.addFreshEntity(golem);
        return true;
    }
}
