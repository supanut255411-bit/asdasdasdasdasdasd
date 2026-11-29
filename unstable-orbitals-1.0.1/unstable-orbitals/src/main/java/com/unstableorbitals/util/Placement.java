package com.unstableorbitals.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

/** Chunk-loaded checks and a small "find ground" helper for mob placement. */
public final class Placement {
    private Placement() {}

    /** True when the chunk containing (x, z) is loaded. Never loads a chunk. */
    public static boolean loaded(ServerLevel level, double x, double z) {
        return level.hasChunkAt(BlockPos.containing(x, level.getMinY() + 1, z));
    }

    /**
     * Finds a Y near {@code yHint} where a 2-high mob fits and the block below is solid.
     * Falls back to yHint + 1 when nothing is found or the chunk is not loaded.
     */
    public static double groundY(ServerLevel level, double x, double yHint, double z) {
        if (!loaded(level, x, z)) {
            return yHint + 1.0;
        }
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int by = Mth.floor(yHint);
        int lo = Heights.min(level) + 1;
        int hi = Heights.max(level) - 2;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int d = 0; d <= 12; d++) {
            int variants = d == 0 ? 1 : 2;
            for (int s = 0; s < variants; s++) {
                int y = s == 0 ? by + d : by - d;
                if (y < lo || y > hi) {
                    continue;
                }
                if (standable(level, pos, bx, y, bz)) {
                    return y;
                }
            }
        }
        return yHint + 1.0;
    }

    private static boolean standable(ServerLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        pos.set(x, y, z);
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        pos.set(x, y + 1, z);
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        pos.set(x, y - 1, z);
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }
}
