package com.unstableorbitals.summon;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.scheduler.Scheduler;
import com.unstableorbitals.strike.Geometry;
import com.unstableorbitals.strike.SpawnPlan;
import com.unstableorbitals.strike.StrikeContext;
import com.unstableorbitals.util.Placement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * The Flamefrags dog cannon: {@code count} tamed wolves in concentric rings around the target
 * (ring spacing 1.5, 12 in the first ring, +6 per ring), 25 per tick. Each wolf is owned by the
 * shooter, wears full-durability wolf armor and gets Speed II + Strength II (+ Invisibility).
 */
public final class WolfPlan implements SpawnPlan {
    private static final double RING_SPACING = 1.5;

    private final StrikeContext ctx;
    private final boolean invisible;
    private final List<Vec3> spots;
    private final int radius;

    public WolfPlan(StrikeContext ctx, int count, boolean invisible) {
        this.ctx = ctx;
        this.invisible = invisible;
        this.spots = Geometry.rings(ctx.target().x, ctx.target().y, ctx.target().z, count, RING_SPACING, ring -> 12 + 6 * (ring - 1));
        this.radius = Geometry.ringsRadius(count, RING_SPACING, ring -> 12 + 6 * (ring - 1)) + 4;
    }

    @Override
    public int total() {
        return spots.size();
    }

    @Override
    public int maxPerTick() {
        return Defaults.WOLVES_PER_TICK;
    }

    @Override
    public int radiusBlocks() {
        return radius;
    }

    @Override
    public boolean cancelOnOwnerDisconnect() {
        return true;
    }

    @Override
    public boolean spawn(int index, long now) {
        ServerPlayer owner = ctx.owner();
        if (owner == null) {
            return true;
        }
        ServerLevel level = ctx.level();
        Vec3 spot = spots.get(index);
        if (!Placement.loaded(level, spot.x, spot.z)) {
            return false;
        }
        double y = Placement.groundY(level, spot.x, ctx.target().y, spot.z);

        var wolf = EntityType.WOLF.create(level, EntitySpawnReason.COMMAND);
        if (wolf == null) {
            return true;
        }
        wolf.setPos(spot.x, y, spot.z);
        wolf.setYRot(level.getRandom().nextFloat() * 360.0F);
        wolf.tame(owner);
        wolf.setPersistenceRequired();
        wolf.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.WOLF_ARMOR));
        wolf.setHealth(wolf.getMaxHealth());
        if (!level.addFreshEntity(wolf)) {
            return true;
        }

        if (invisible) {
            Effects.giveInfinite(ctx.server(), wolf, "minecraft:invisibility", 0);
        }
        Effects.giveInfinite(ctx.server(), wolf, "minecraft:speed", 1);
        Effects.giveInfinite(ctx.server(), wolf, "minecraft:strength", 1);

        int lifetime = OrbitalConfig.get().wolfLifetimeSeconds;
        if (lifetime > 0) {
            UUID id = wolf.getUUID();
            Scheduler.runLater(lifetime * 20, () -> {
                var entity = level.getEntity(id);
                if (entity != null && !entity.isRemoved()) {
                    entity.discard();
                }
            });
        }
        return true;
    }
}
