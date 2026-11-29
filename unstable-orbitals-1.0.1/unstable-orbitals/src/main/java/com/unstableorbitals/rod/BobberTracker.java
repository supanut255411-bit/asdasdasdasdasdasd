package com.unstableorbitals.rod;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side map of rodId -> bobber entity. The bobber belongs to the ROD, not to the player: a
 * player can have several rods cast at once. {@link com.unstableorbitals.mixin.FishingHookMixin}
 * uses {@link #isTracked(UUID)} to stop vanilla from discarding these bobbers.
 */
public final class BobberTracker {
    private record Entry(UUID bobberId, ResourceKey<Level> dimension) {}

    private static final Map<UUID, Entry> BY_ROD = new HashMap<>();
    private static final Set<UUID> BOBBER_IDS = new HashSet<>();

    private BobberTracker() {}

    /** Used by the mixin on every FishingHook tick. */
    public static boolean isTracked(UUID entityId) {
        return BOBBER_IDS.contains(entityId);
    }

    /** Casts a new persistent bobber for the rod. Returns null if it could not be spawned. */
    public static FishingHook cast(ServerPlayer player, ServerLevel level, UUID rodId) {
        FishingHook hook = new FishingHook(player, level, 0, 0);
        if (!level.addFreshEntity(hook)) {
            return null;
        }
        BY_ROD.put(rodId, new Entry(hook.getUUID(), level.dimension()));
        BOBBER_IDS.add(hook.getUUID());
        detachVanillaPointer(player);
        return hook;
    }

    /**
     * Vanilla points Player.fishing at the newest hook, which would make a vanilla rod "reel in" our
     * persistent bobber. Our bobbers are never meant to be driven by vanilla, so clear the pointer.
     */
    public static void detachVanillaPointer(ServerPlayer player) {
        FishingHook pointed = player.fishing;
        if (pointed != null && BOBBER_IDS.contains(pointed.getUUID())) {
            player.fishing = null;
        }
    }

    /** The live bobber of a rod, or null (and the stale entry is cleaned) when it is gone. */
    public static FishingHook find(MinecraftServer server, UUID rodId) {
        Entry entry = BY_ROD.get(rodId);
        if (entry == null) {
            return null;
        }
        ServerLevel level = server.getLevel(entry.dimension());
        Entity entity = level == null ? null : level.getEntity(entry.bobberId());
        if (entity instanceof FishingHook hook && !hook.isRemoved()) {
            return hook;
        }
        BY_ROD.remove(rodId);
        BOBBER_IDS.remove(entry.bobberId());
        return null;
    }

    public static boolean hasEntry(UUID rodId) {
        return BY_ROD.containsKey(rodId);
    }

    /** Forgets the rod's bobber and removes the entity. */
    public static void release(MinecraftServer server, UUID rodId) {
        Entry entry = BY_ROD.remove(rodId);
        if (entry == null) {
            return;
        }
        BOBBER_IDS.remove(entry.bobberId());
        ServerLevel level = server.getLevel(entry.dimension());
        Entity entity = level == null ? null : level.getEntity(entry.bobberId());
        if (entity != null && !entity.isRemoved()) {
            entity.discard();
        }
    }

    /** Drops entries whose bobber no longer exists (killed, chunk unloaded, rod destroyed). */
    public static void sweep(MinecraftServer server) {
        for (UUID rodId : new ArrayList<>(BY_ROD.keySet())) {
            find(server, rodId);
        }
    }

    public static void clear() {
        BY_ROD.clear();
        BOBBER_IDS.clear();
    }
}
