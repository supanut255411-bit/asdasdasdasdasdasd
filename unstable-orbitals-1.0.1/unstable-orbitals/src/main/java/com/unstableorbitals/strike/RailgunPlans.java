package com.unstableorbitals.strike;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.util.Heights;
import com.unstableorbitals.util.Placement;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Railguns: flaming, piercing, very high damage arrows that fall straight down. */
public final class RailgunPlans {
    private RailgunPlans() {}

    /**
     * Since 1.21.5 an arrow's pierce level is no longer settable by hand (the setter is private): it is read from
     * the weapon the arrow was fired from. So the arrow is created with a bow that carries Piercing 127, which
     * gives it a pierce level of 127 (the maximum of the byte it is stored in).
     */
    private static ItemStack piercingBow(ServerLevel level) {
        ItemStack bow = new ItemStack(Items.BOW);
        var piercing = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PIERCING);
        bow.enchant(piercing, 127);
        return bow;
    }

    private static boolean spawnArrow(ServerLevel level, ServerPlayer owner, Vec3 p, double speed, double damage) {
        Arrow arrow = new Arrow(level, p.x, p.y, p.z, new ItemStack(Items.ARROW), piercingBow(level));
        arrow.setOwner(owner);
        arrow.setBaseDamage(damage);
        arrow.setRemainingFireTicks(20 * 100);
        arrow.setNoGravity(true);
        arrow.shoot(0.0, -1.0, 0.0, (float) speed, 0.0F);
        return level.addFreshEntity(arrow);
    }

    private static double startY(StrikeContext ctx, int height) {
        return Math.min(Heights.max(ctx.level()) - 1.0, ctx.target().y + height);
    }

    /** A tight disc of {@code arrows} arrows (random spread radius {@code spread}). */
    public static SpawnPlan railgun(StrikeContext ctx, int arrows, double speed, double spread) {
        RandomSource random = ctx.level().getRandom();
        double y = startY(ctx, Defaults.RAILGUN_HEIGHT);
        List<Vec3> positions = new ArrayList<>(arrows);
        for (int i = 0; i < arrows; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double r = spread * Math.sqrt(random.nextDouble());
            positions.add(new Vec3(ctx.target().x + Math.cos(angle) * r, y + random.nextDouble() * 4.0,
                    ctx.target().z + Math.sin(angle) * r));
        }
        return new ArrowPlan(ctx, positions, speed, (int) Math.ceil(spread) + 4);
    }

    /** A horizontal line of arrows perpendicular to the direction the shooter was facing. */
    public static SpawnPlan wide(StrikeContext ctx, int arrows, double spacing) {
        double y = startY(ctx, Defaults.RAILGUN_HEIGHT);
        double yawRad = Math.toRadians(ctx.yaw());
        // Facing vector in the XZ plane (Minecraft yaw 0 = +Z), the line runs perpendicular to it.
        double facingX = -Math.sin(yawRad);
        double facingZ = Math.cos(yawRad);
        double perpX = -facingZ;
        double perpZ = facingX;
        List<Vec3> positions = new ArrayList<>(arrows);
        for (int i = 0; i < arrows; i++) {
            double offset = (i - (arrows - 1) / 2.0) * spacing;
            positions.add(new Vec3(ctx.target().x + perpX * offset, y, ctx.target().z + perpZ * offset));
        }
        int radius = (int) Math.ceil(arrows * spacing / 2.0) + 4;
        return new ArrowPlan(ctx, positions, Defaults.RAILGUN_SPEED, radius);
    }

    /** grid x grid arrows, spacing 1.5, falling from target Y + 60. */
    public static SpawnPlan aerial(StrikeContext ctx, int grid) {
        int g = Math.max(1, grid);
        double y = startY(ctx, Defaults.RAILGUN_AERIAL_HEIGHT);
        double baseX = Mth.floor(ctx.target().x) + 0.5;
        double baseZ = Mth.floor(ctx.target().z) + 0.5;
        List<Vec3> positions = new ArrayList<>(g * g);
        for (int ix = 0; ix < g; ix++) {
            for (int iz = 0; iz < g; iz++) {
                positions.add(new Vec3(baseX + (ix - (g - 1) / 2.0) * 1.5, y, baseZ + (iz - (g - 1) / 2.0) * 1.5));
            }
        }
        return new ArrowPlan(ctx, positions, Defaults.RAILGUN_SPEED, (int) Math.ceil(g * 1.5 / 2.0) + 4);
    }

    private static final class ArrowPlan implements SpawnPlan {
        private final StrikeContext ctx;
        private final List<Vec3> positions;
        private final double speed;
        private final int radius;

        ArrowPlan(StrikeContext ctx, List<Vec3> positions, double speed, int radius) {
            this.ctx = ctx;
            this.positions = positions;
            this.speed = speed;
            this.radius = radius;
        }

        @Override
        public int total() {
            return positions.size();
        }

        @Override
        public int radiusBlocks() {
            return radius;
        }

        @Override
        public boolean cancelOnOwnerDisconnect() {
            return true;
        }

        @Override
        public boolean spawn(int index, long now) {
            Vec3 p = positions.get(index);
            if (!Placement.loaded(ctx.level(), p.x, p.z)) {
                return false;
            }
            ServerPlayer owner = ctx.owner();
            if (owner == null) {
                return true;
            }
            spawnArrow(ctx.level(), owner, p, speed, OrbitalConfig.get().railgunDamage);
            return true;
        }
    }
}
