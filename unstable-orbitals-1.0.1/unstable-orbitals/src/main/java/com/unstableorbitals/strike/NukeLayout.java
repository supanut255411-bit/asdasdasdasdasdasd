package com.unstableorbitals.strike;

import com.unstableorbitals.config.Defaults;

import java.util.ArrayList;
import java.util.List;

/**
 * Where every TNT of a nuke should be at the moment it detonates ("landing" point) and where it is launched
 * from ("start" point), both as horizontal offsets from the target. No Minecraft classes, so it can be tested alone.
 *
 * <ul>
 *   <li>Centre cluster: a solid lattice sphere. Starts exactly above its landing point and just falls.</li>
 *   <li>Ring i: radius {@code first + spacing * (i - 1)}, {@code max(8, round(radius * density))} TNT.
 *       Starts close to the centre line and is launched outwards, so the rings open up during the fall.</li>
 * </ul>
 */
public final class NukeLayout {
    private final double[] landX;
    private final double[] landY;
    private final double[] landZ;
    private final double[] startX;
    private final double[] startZ;
    private final double maxRadius;

    private NukeLayout(List<double[]> points, double maxRadius) {
        int n = points.size();
        landX = new double[n];
        landY = new double[n];
        landZ = new double[n];
        startX = new double[n];
        startZ = new double[n];
        for (int i = 0; i < n; i++) {
            double[] p = points.get(i);
            landX[i] = p[0];
            landY[i] = p[1];
            landZ[i] = p[2];
            startX[i] = p[3];
            startZ[i] = p[4];
        }
        this.maxRadius = maxRadius;
    }

    public int size() {
        return landX.length;
    }

    public double landX(int i) {
        return landX[i];
    }

    public double landY(int i) {
        return landY[i];
    }

    public double landZ(int i) {
        return landZ[i];
    }

    public double startX(int i) {
        return startX[i];
    }

    public double startZ(int i) {
        return startZ[i];
    }

    /** Radius of the outermost ring (or of the sphere when there are no rings). */
    public double maxRadius() {
        return maxRadius;
    }

    public static double ringRadius(int ring) {
        return Defaults.NUKE_FIRST_RING_RADIUS + Defaults.NUKE_RING_SPACING * (ring - 1);
    }

    public static int ringCount(int ring) {
        return Math.max(8, (int) Math.round(ringRadius(ring) * Defaults.NUKE_TNT_PER_RING_RADIUS));
    }

    /** Most rings whose landing area is guaranteed to be inside the force-loaded chunks. */
    public static int maxRings() {
        return Math.max(1, (int) Math.floor((Defaults.NUKE_MAX_RING_RADIUS - Defaults.NUKE_FIRST_RING_RADIUS)
                / Defaults.NUKE_RING_SPACING) + 1);
    }

    public static NukeLayout build(int rings) {
        List<double[]> points = new ArrayList<>();

        // Centre cluster (1 block lattice sphere), falls straight down.
        double r = Defaults.NUKE_CLUSTER_RADIUS;
        int k = (int) Math.ceil(r);
        for (int x = -k; x <= k; x++) {
            for (int y = -k; y <= k; y++) {
                for (int z = -k; z <= k; z++) {
                    if (x * x + y * y + z * z <= r * r) {
                        points.add(new double[] {x, y, z, x, z});
                    }
                }
            }
        }

        int ringsUsed = Math.max(1, Math.min(rings, maxRings()));
        double f = Defaults.NUKE_LAUNCH_START_FRACTION;
        for (int ring = 1; ring <= ringsUsed; ring++) {
            double radius = ringRadius(ring);
            int count = ringCount(ring);
            double offset = (ring % 2 == 0) ? Math.PI / count : 0.0;
            for (int i = 0; i < count; i++) {
                double angle = offset + (Math.PI * 2.0 * i) / count;
                double lx = Math.cos(angle) * radius;
                double lz = Math.sin(angle) * radius;
                points.add(new double[] {lx, 0.0, lz, lx * f, lz * f});
            }
        }
        return new NukeLayout(points, ringRadius(ringsUsed));
    }
}
