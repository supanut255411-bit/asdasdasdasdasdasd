package com.unstableorbitals.strike;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.core.Log;
import com.unstableorbitals.rod.RodData;
import com.unstableorbitals.scheduler.Scheduler;
import com.unstableorbitals.summon.BossPlan;
import com.unstableorbitals.summon.GolemPlan;
import com.unstableorbitals.summon.WolfPlan;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Turns a fired rod into a running strike. */
public final class StrikeLauncher {
    private StrikeLauncher() {}

    /**
     * Calls the strike of {@code rod} in at {@code target}.
     *
     * @return true when a strike was started
     */
    public static boolean launch(ServerPlayer player, ServerLevel level, Vec3 target, RodData rod) {
        StrikeContext ctx = new StrikeContext(level.getServer(), level, player.getUUID(), player.getName().getString(),
                target, rod, player.getYRot());

        SpawnPlan plan = null;
        switch (rod.type()) {
            case STAB -> plan = TntPlans.stab(ctx, rod.getInt("width", Defaults.STAB_WIDTH));
            case NUKE -> plan = TntPlans.nuke(ctx, rod.getInt("rings", Defaults.NUKE_RINGS));
            case CHAOS -> plan = TntPlans.chaos(ctx, rod.getInt("size", Defaults.CHAOS_SIZE));
            case WITHERNUKE -> plan = SkullPlans.nuke(ctx, rod.getInt("rings", Defaults.WITHER_NUKE_RINGS));
            case WITHERSTAB -> plan = SkullPlans.stab(ctx, rod.getInt("grid", Defaults.WITHER_STAB_GRID));
            case RAILGUN -> plan = RailgunPlans.railgun(ctx, rod.getInt("arrows", Defaults.RAILGUN_ARROWS),
                    rod.getDouble("speed", Defaults.RAILGUN_SPEED), rod.getDouble("spread", Defaults.RAILGUN_SPREAD));
            case RAILGUNWIDE -> plan = RailgunPlans.wide(ctx, rod.getInt("arrows", Defaults.RAILGUN_WIDE_ARROWS),
                    rod.getDouble("spacing", Defaults.RAILGUN_WIDE_SPACING));
            case RAILGUNAERIAL -> plan = RailgunPlans.aerial(ctx, rod.getInt("grid", Defaults.RAILGUN_AERIAL_GRID));
            case WOLF -> plan = new WolfPlan(ctx, rod.getInt("count", Defaults.WOLF_COUNT), rod.getBoolean("invisible", true));
            case BOSS -> plan = new BossPlan(ctx, rod.getString("boss", "warden"));
            case GOLEM -> plan = new GolemPlan(ctx, rod.getInt("count", Defaults.GOLEM_COUNT));
            case WITHER -> {
                WitherCannonJob.start(ctx, rod.getInt("delay", Defaults.WITHER_DELAY), rod.getInt("range", Defaults.WITHER_RANGE));
                logStrike(player, level, target, rod);
                return true;
            }
            default -> {
                return false;
            }
        }

        Scheduler.addJob(new StrikeJob(ctx, plan));
        logStrike(player, level, target, rod);
        return true;
    }

    private static void logStrike(ServerPlayer player, ServerLevel level, Vec3 target, RodData rod) {
        Log.strike(player.getName().getString(), player.getUUID().toString(), rod.type().id(), rod.settingsSummary(),
                level.dimension().identifier().toString(), target.x, target.y, target.z);
    }
}
