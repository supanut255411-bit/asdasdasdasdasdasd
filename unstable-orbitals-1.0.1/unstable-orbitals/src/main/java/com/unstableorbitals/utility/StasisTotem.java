package com.unstableorbitals.utility;

import com.unstableorbitals.rod.RodData;
import com.unstableorbitals.rod.RodType;
import com.unstableorbitals.scheduler.Scheduler;
import com.unstableorbitals.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.UUID;

/**
 * Stasis totem: a totem of undying tagged with a destination. When vanilla's totem protection consumes
 * THIS totem (see LivingEntityMixin), the player is teleported 10 ticks (0.5 s) later.
 */
public final class StasisTotem {
    public static final int DELAY_TICKS = 10;

    private StasisTotem() {}

    public record Destination(String dimension, double x, double y, double z) {}

    /**
     * The destination of the totem that vanilla is about to consume (main hand first, like vanilla),
     * or null when that totem is a normal one.
     */
    public static Destination peek(LivingEntity entity) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = entity.getItemInHand(hand);
            if (stack.is(Items.TOTEM_OF_UNDYING)) {
                RodData data = RodData.read(stack);
                if (data != null && data.type() == RodType.STASISTOTEM && data.has("x") && data.has("y") && data.has("z")) {
                    return new Destination(data.getString("dim", "minecraft:overworld"),
                            data.getDouble("x", 0.0), data.getDouble("y", 0.0), data.getDouble("z", 0.0));
                }
                return null;
            }
        }
        return null;
    }

    /** Schedules the teleport exactly 10 ticks after the totem popped. */
    public static void schedule(ServerPlayer player, Destination destination) {
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        UUID id = player.getUUID();
        Fx.actionBar(player, "Stasis totem: teleporting in 0.5 s", ChatFormatting.LIGHT_PURPLE);
        Scheduler.runLater(DELAY_TICKS, () ->
                StasisRod.teleport(server, id, destination.dimension(), destination.x(), destination.y(), destination.z()));
    }
}
