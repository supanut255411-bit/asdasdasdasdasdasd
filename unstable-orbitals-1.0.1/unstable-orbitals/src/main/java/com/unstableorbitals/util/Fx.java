package com.unstableorbitals.util;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Vanilla-only feedback: particles, sounds, action bar. */
public final class Fx {
    private Fx() {}

    public static Component text(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(color);
    }

    public static void actionBar(ServerPlayer player, String text, ChatFormatting color) {
        if (player != null) {
            player.displayClientMessage(text(text, color), true);
        }
    }

    public static void sound(ServerLevel level, double x, double y, double z, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, x, y, z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void particle(ServerLevel level, ParticleOptions particle, double x, double y, double z,
                                int count, double spread, double speed) {
        level.sendParticles(particle, x, y, z, count, spread, spread, spread, speed);
    }

    /** Cue played at the target when a strike is called in. */
    public static void warningStart(ServerLevel level, Vec3 target) {
        sound(level, target.x, target.y, target.z, SoundEvents.BEACON_ACTIVATE, 4.0F, 1.2F);
        sound(level, target.x, target.y, target.z, SoundEvents.LIGHTNING_BOLT_THUNDER, 2.0F, 1.5F);
    }

    /** Ring of END_ROD (outer) and SMOKE (inner) particles plus a thin sky beam, drawn every warning tick. */
    public static void warningRing(ServerLevel level, Vec3 center, double radius, long elapsed) {
        int points = 32;
        double spin = elapsed * 0.25;
        double r = Math.max(1.5, radius);
        for (int i = 0; i < points; i++) {
            double a = spin + (Math.PI * 2.0 * i) / points;
            level.sendParticles(ParticleTypes.END_ROD,
                    center.x + Math.cos(a) * r, center.y + 0.3, center.z + Math.sin(a) * r,
                    1, 0.0, 0.0, 0.0, 0.0);
            if (i % 2 == 0) {
                level.sendParticles(ParticleTypes.SMOKE,
                        center.x + Math.cos(a) * r * 0.6, center.y + 0.3, center.z + Math.sin(a) * r * 0.6,
                        1, 0.0, 0.02, 0.0, 0.0);
            }
        }
        for (int h = 2; h <= 30; h += 4) {
            level.sendParticles(ParticleTypes.END_ROD, center.x, center.y + h, center.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
    }
}
