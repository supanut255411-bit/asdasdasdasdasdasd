package com.unstableorbitals.strike;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Pure position generators (no world access). */
public final class Geometry {
    private Geometry() {}

    /** TNT / skull count of nuke ring {@code ring} (1-based): radius = 3 * ring, count = max(8, round(2*pi*r/2)). */
    public static int nukeRingCount(int ring) {
        double radius = ring * 3.0;
        return Math.max(8, (int) Math.round(2.0 * Math.PI * radius / 2.0));
    }

    /** Concentric nuke rings (without the center cluster). Slightly staggered in Y. */
    public static List<Vec3> nukeRings(double cx, double y, double cz, int rings) {
        List<Vec3> out = new ArrayList<>();
        for (int ring = 1; ring <= rings; ring++) {
            double radius = ring * 3.0;
            int count = nukeRingCount(ring);
            double offset = (ring % 2 == 0) ? Math.PI / count : 0.0;
            double stagger = (ring % 3) * 0.4;
            for (int k = 0; k < count; k++) {
                double angle = offset + (Math.PI * 2.0 * k) / count;
                out.add(new Vec3(cx + Math.cos(angle) * radius, y + stagger, cz + Math.sin(angle) * radius));
            }
        }
        return out;
    }

    /** Solid lattice sphere (1 block spacing) used as the nuke's center cluster. */
    public static List<Vec3> sphere(double cx, double cy, double cz, double radius) {
        List<Vec3> out = new ArrayList<>();
        int k = (int) Math.ceil(radius);
        double r2 = radius * radius;
        for (int x = -k; x <= k; x++) {
            for (int y = -k; y <= k; y++) {
                for (int z = -k; z <= k; z++) {
                    if (x * x + y * y + z * z <= r2) {
                        out.add(new Vec3(cx + x, cy + y, cz + z));
                    }
                }
            }
        }
        return out;
    }

    /**
     * Concentric rings around (cx, cz): ring k (1-based) has radius {@code spacing * k} and holds
     * {@code capacity(k)} points, until {@code count} points exist.
     */
    public static List<Vec3> rings(double cx, double y, double cz, int count, double spacing, IntUnaryOperator capacity) {
        List<Vec3> out = new ArrayList<>();
        int ring = 1;
        while (out.size() < count && ring < 10_000) {
            double radius = spacing * ring;
            int cap = Math.max(1, capacity.applyAsInt(ring));
            int here = Math.min(cap, count - out.size());
            double offset = (ring % 2 == 0) ? Math.PI / cap : 0.0;
            for (int k = 0; k < here; k++) {
                double angle = offset + (Math.PI * 2.0 * k) / cap;
                out.add(new Vec3(cx + Math.cos(angle) * radius, y, cz + Math.sin(angle) * radius));
            }
            ring++;
        }
        return out;
    }

    /** Radius (blocks) that the rings() layout reaches for {@code count} points. */
    public static int ringsRadius(int count, double spacing, IntUnaryOperator capacity) {
        int total = 0;
        int ring = 0;
        while (total < count && ring < 10_000) {
            ring++;
            total += Math.max(1, capacity.applyAsInt(ring));
        }
        return (int) Math.ceil(ring * spacing);
    }
}
