package com.unstableorbitals.utility;

import com.unstableorbitals.rod.Target;
import com.unstableorbitals.util.Fx;
import com.unstableorbitals.util.Heights;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.Set;

/** Mafia rod: a hooked PLAYER is sent to (their X, dimension min Y - 64, their Z), where the void kills them. */
public final class MafiaRod {
    private MafiaRod() {}

    /** @return true when a player was hooked and sent into the void (the rod is then consumed). */
    public static boolean fire(ServerPlayer user, Target target) {
        if (!(target.entity() instanceof ServerPlayer victim) || !victim.isAlive()) {
            Fx.actionBar(user, "Mafia rod: no player hooked.", ChatFormatting.RED);
            return false;
        }
        ServerLevel level = (ServerLevel) victim.level();
        double y = Heights.min(level) - 64;
        Fx.particle(level, ParticleTypes.SMOKE, victim.getX(), victim.getY() + 1.0, victim.getZ(), 30, 0.4, 0.02);
        Fx.sound(level, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.5F);
        victim.teleportTo(level, victim.getX(), y, victim.getZ(), Set.of(), victim.getYRot(), victim.getXRot(), false);
        return true;
    }
}
