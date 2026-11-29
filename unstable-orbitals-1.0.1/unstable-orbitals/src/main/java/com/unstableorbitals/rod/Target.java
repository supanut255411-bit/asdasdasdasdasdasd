package com.unstableorbitals.rod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * What a rod was fired at. {@code entity} and {@code block} may be null.
 *
 * @param level  the level the target is in
 * @param pos    the exact position (hooked entity position, bobber position or ray hit)
 * @param entity the hooked / looked-at entity, if any
 * @param block  the block at or next to the target, if any
 */
public record Target(ServerLevel level, Vec3 pos, Entity entity, BlockPos block) {}
