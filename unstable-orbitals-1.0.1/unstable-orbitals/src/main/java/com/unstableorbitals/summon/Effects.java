package com.unstableorbitals.summon;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;

/**
 * Applies infinite, particle-less mob effects through the vanilla /effect command. This depends only
 * on vanilla command syntax, not on the (frequently renamed) MobEffects field names.
 */
public final class Effects {
    private Effects() {}

    /** /effect give <uuid> <effect> infinite <amplifier> true  (amplifier 0 = level I, 1 = level II). */
    public static void giveInfinite(MinecraftServer server, Entity entity, String effectId, int amplifier) {
        String command = "effect give " + entity.getStringUUID() + " " + effectId + " infinite " + amplifier + " true";
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}
