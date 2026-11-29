package com.unstableorbitals.strike;

import com.unstableorbitals.rod.RodData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Everything a strike needs. The owner is looked up by UUID on demand because strikes outlive ticks.
 *
 * @param yaw the shooter's yaw when the rod was fired (used by railgunwide)
 */
public record StrikeContext(MinecraftServer server, ServerLevel level, UUID ownerId, String ownerName,
                            Vec3 target, RodData rod, float yaw) {

    /** The owner if online, otherwise null. */
    public ServerPlayer owner() {
        return server.getPlayerList().getPlayer(ownerId);
    }
}
