package com.unstableorbitals.util;

import net.minecraft.server.level.ServerLevel;

/** The real build limits of a dimension (never hard-code -64 / 320). */
public final class Heights {
    private Heights() {}

    /** Lowest Y of the dimension (bedrock level in the overworld). */
    public static int min(ServerLevel level) {
        return level.getMinY();
    }

    /** Highest placeable Y of the dimension (inclusive). */
    public static int max(ServerLevel level) {
        return level.getMinY() + level.getHeight() - 1;
    }
}
