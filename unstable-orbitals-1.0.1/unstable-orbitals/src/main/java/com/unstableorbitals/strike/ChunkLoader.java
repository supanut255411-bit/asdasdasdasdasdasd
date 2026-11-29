package com.unstableorbitals.strike;

import com.unstableorbitals.core.Log;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reference-counted chunk force-loading around strike targets. Only chunks that WE forced are
 * released again (chunks an admin forced with /forceload are never touched). Chunks we hold are
 * written to config/unstable_orbitals_forced.txt so that a crash in the middle of a strike cannot
 * leave them force-loaded forever: they are released on the next server start.
 */
public final class ChunkLoader {
    private static final int MAX_CHUNK_RADIUS = 5;

    private record Forced(ResourceKey<Level> dimension, int cx, int cz) {}

    private static final Map<String, Integer> REFS = new HashMap<>();
    private static final Map<String, Forced> OWNED = new HashMap<>();

    private ChunkLoader() {}

    public static final class Handle {
        private final ServerLevel level;
        private final List<int[]> chunks;
        private boolean released;

        private Handle(ServerLevel level, List<int[]> chunks) {
            this.level = level;
            this.chunks = chunks;
        }

        public void release() {
            if (released) {
                return;
            }
            released = true;
            for (int[] c : chunks) {
                unref(level, c[0], c[1]);
            }
            persist();
        }
    }

    private static String key(ServerLevel level, int cx, int cz) {
        return level.dimension().identifier() + "|" + cx + "|" + cz;
    }

    /** Force-loads the chunks within {@code radiusBlocks} of {@code center}. Always returns a handle. */
    public static Handle acquire(ServerLevel level, BlockPos center, int radiusBlocks) {
        int radius = Math.min(MAX_CHUNK_RADIUS, (Math.max(0, radiusBlocks) >> 4) + 1);
        int centerX = center.getX() >> 4;
        int centerZ = center.getZ() >> 4;
        List<int[]> chunks = new ArrayList<>();
        try {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int cx = centerX + dx;
                    int cz = centerZ + dz;
                    ref(level, cx, cz);
                    chunks.add(new int[] {cx, cz});
                }
            }
            persist();
        } catch (Throwable t) {
            Log.error("Could not force-load chunks around a strike target", t);
        }
        return new Handle(level, chunks);
    }

    private static void ref(ServerLevel level, int cx, int cz) {
        String k = key(level, cx, cz);
        int refs = REFS.merge(k, 1, Integer::sum);
        if (refs == 1) {
            // setChunkForced returns true only when the forced state really changed, i.e. the chunk was NOT forced
            // yet (by /forceload or another mod). Only then do we own it and may release it again later.
            boolean changed = level.setChunkForced(cx, cz, true);
            if (changed) {
                OWNED.put(k, new Forced(level.dimension(), cx, cz));
            }
        }
    }

    private static void unref(ServerLevel level, int cx, int cz) {
        String k = key(level, cx, cz);
        Integer refs = REFS.get(k);
        if (refs == null) {
            return;
        }
        if (refs > 1) {
            REFS.put(k, refs - 1);
            return;
        }
        REFS.remove(k);
        Forced forced = OWNED.remove(k);
        if (forced != null) {
            level.setChunkForced(cx, cz, false);
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("unstable_orbitals_forced.txt");
    }

    private static void persist() {
        try {
            Path path = file();
            if (OWNED.isEmpty()) {
                Files.deleteIfExists(path);
                return;
            }
            List<String> lines = new ArrayList<>();
            for (Forced f : OWNED.values()) {
                lines.add(f.dimension().identifier() + " " + f.cx() + " " + f.cz());
            }
            Files.createDirectories(path.getParent());
            Files.write(path, lines, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            Log.warn("Could not update the forced-chunk journal: {}", e.toString());
        }
    }

    /** Server start: releases chunks a previous (crashed) run left force-loaded. */
    public static void recover(MinecraftServer server) {
        Path path = file();
        try {
            if (!Files.exists(path)) {
                return;
            }
            int released = 0;
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                String[] parts = line.trim().split(" ");
                if (parts.length != 3) {
                    continue;
                }
                Identifier id = Identifier.tryParse(parts[0]);
                if (id == null) {
                    continue;
                }
                ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
                if (level == null) {
                    continue;
                }
                level.setChunkForced(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), false);
                released++;
            }
            Files.deleteIfExists(path);
            if (released > 0) {
                Log.info("Released {} chunks left force-loaded by an interrupted strike", released);
            }
        } catch (IOException | RuntimeException e) {
            Log.warn("Could not recover the forced-chunk journal: {}", e.toString());
        }
    }

    /** Server stop: release everything we still hold. */
    public static void releaseAll(MinecraftServer server) {
        try {
            for (Forced f : new ArrayList<>(OWNED.values())) {
                ServerLevel level = server.getLevel(f.dimension());
                if (level != null) {
                    level.setChunkForced(f.cx(), f.cz(), false);
                }
            }
        } catch (RuntimeException e) {
            Log.warn("Could not release forced chunks on shutdown: {}", e.toString());
        }
        OWNED.clear();
        REFS.clear();
        persist();
    }
}
