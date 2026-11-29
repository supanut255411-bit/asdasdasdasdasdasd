package com.unstableorbitals.utility;

import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.rod.RodData;
import com.unstableorbitals.scheduler.Scheduler;
import com.unstableorbitals.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Set;
import java.util.UUID;

/** Stasis rod: right-click teleports the user to the destination saved on the rod (x, y, z, dimension). */
public final class StasisRod {
    private StasisRod() {}

    public static ServerLevel levelOf(MinecraftServer server, String dimension) {
        Identifier id = Identifier.tryParse(dimension);
        if (id == null) {
            return null;
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, id);
        return server.getLevel(key);
    }

    /** Called from the rod handler: consumes the rod (unless infinite) and teleports after stasisDelayTicks. */
    public static void use(ServerPlayer player, ServerLevel level, ItemStack stack, RodData rod) {
        if (!rod.has("x") || !rod.has("y") || !rod.has("z")) {
            Fx.actionBar(player, "This stasis rod has no destination.", ChatFormatting.RED);
            return;
        }
        MinecraftServer server = level.getServer();
        String dimension = rod.getString("dim", "minecraft:overworld");
        if (levelOf(server, dimension) == null) {
            Fx.actionBar(player, "The saved dimension no longer exists.", ChatFormatting.RED);
            return;
        }
        double x = rod.getDouble("x", 0.0);
        double y = rod.getDouble("y", 0.0);
        double z = rod.getDouble("z", 0.0);

        if (!rod.infinite()) {
            stack.shrink(1);
        }
        departureFx(level, player);
        int delay = OrbitalConfig.get().stasisDelayTicks;
        UUID id = player.getUUID();
        if (delay <= 0) {
            teleport(server, id, dimension, x, y, z);
        } else {
            Scheduler.runLater(delay, () -> teleport(server, id, dimension, x, y, z));
        }
    }

    private static void departureFx(ServerLevel level, ServerPlayer player) {
        Fx.sound(level, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
        Fx.particle(level, ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.4, 0.3);
    }

    /** Teleports an online player; used by the stasis rod and the stasis totem. */
    public static void teleport(MinecraftServer server, UUID playerId, String dimension, double x, double y, double z) {
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player == null || !player.isAlive()) {
            return;
        }
        ServerLevel destination = levelOf(server, dimension);
        if (destination == null) {
            return;
        }
        player.teleportTo(destination, x, y, z, Set.of(), player.getYRot(), player.getXRot(), true);
        Fx.sound(destination, x, y, z, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
        Fx.particle(destination, ParticleTypes.PORTAL, x, y + 1.0, z, 40, 0.4, 0.3);
    }
}
