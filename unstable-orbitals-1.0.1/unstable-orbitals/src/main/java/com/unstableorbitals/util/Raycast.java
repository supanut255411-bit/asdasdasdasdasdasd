package com.unstableorbitals.util;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** Look-direction helpers (block hit and entity hit) for RAYCAST mode and /osc give crosshair. */
public final class Raycast {
    private Raycast() {}

    /** The exact point of the block the player is looking at, or null when nothing is within range. */
    public static Vec3 blockHit(ServerPlayer player, double range) {
        HitResult hit = player.pick(range, 1.0F, false);
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getLocation();
        }
        return null;
    }

    /**
     * Like {@link #blockHit} but nudged 0.6 blocks out of the face that was hit, so the point is free
     * space (used for stasis destinations).
     */
    public static Vec3 blockHitOutside(ServerPlayer player, double range) {
        HitResult hit = player.pick(range, 1.0F, false);
        if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
            Vec3 loc = blockHit.getLocation();
            return loc.add(blockHit.getDirection().getStepX() * 0.6,
                    blockHit.getDirection().getStepY() * 0.6,
                    blockHit.getDirection().getStepZ() * 0.6);
        }
        return null;
    }

    /** The entity the player is looking at (closer than any block in the way), or null. */
    public static Entity entityHit(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.x * range, look.y * range, look.z * range);

        double limit = range;
        HitResult blockHit = player.pick(range, 1.0F, false);
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            limit = eye.distanceTo(blockHit.getLocation());
        }

        AABB search = player.getBoundingBox().expandTowards(look.x * range, look.y * range, look.z * range).inflate(1.0);
        Entity best = null;
        double bestDistance = limit;
        for (Entity candidate : player.level().getEntities(player, search, e -> !e.isSpectator() && e.isPickable())) {
            AABB box = candidate.getBoundingBox().inflate(candidate.getPickRadius());
            if (box.contains(eye)) {
                return candidate;
            }
            Optional<Vec3> hit = box.clip(eye, end);
            if (hit.isPresent()) {
                double distance = eye.distanceTo(hit.get());
                if (distance < bestDistance) {
                    best = candidate;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }
}
