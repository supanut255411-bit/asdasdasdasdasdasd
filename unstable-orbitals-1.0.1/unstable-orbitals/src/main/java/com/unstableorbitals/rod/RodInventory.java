package com.unstableorbitals.rod;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Inventory helpers for rods that are consumed some time after they were used. */
public final class RodInventory {
    private RodInventory() {}

    /** Removes one rod with the given rodId from the owner's inventory. Returns false if not found. */
    public static boolean consume(MinecraftServer server, UUID ownerId, UUID rodId) {
        ServerPlayer player = server.getPlayerList().getPlayer(ownerId);
        if (player == null) {
            return false;
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            RodData data = RodData.read(stack);
            if (data != null && rodId.equals(data.rodId())) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }
}
