package com.unstableorbitals.rod;

import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.core.Log;
import com.unstableorbitals.strike.StrikeLauncher;
import com.unstableorbitals.strike.WitherCannonJob;
import com.unstableorbitals.utility.MafiaRod;
import com.unstableorbitals.utility.RedstoneRod;
import com.unstableorbitals.utility.StasisRod;
import com.unstableorbitals.utility.ThornsRod;
import com.unstableorbitals.util.Fx;
import com.unstableorbitals.util.Raycast;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Intercepts right-clicks with our rods (Fabric UseItemCallback, SUCCESS so vanilla fishing never runs).
 *
 * <p>BOBBER mode: first click casts a persistent bobber tied to the rod, the next click reels in and fires.
 * RAYCAST mode: one click fires at what the player is looking at. A 5-tick per-rod debounce prevents double fires.
 */
public final class RodUseHandler {
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    private RodUseHandler() {}

    public static void register() {
        UseItemCallback.EVENT.register(RodUseHandler::onUse);
    }

    private static InteractionResult onUse(Player player, Level level, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        RodData rod = null;
        ItemStack stack = ItemStack.EMPTY;
        try {
            stack = serverPlayer.getItemInHand(hand);
            if (stack.is(Items.FISHING_ROD)) {
                BobberTracker.detachVanillaPointer(serverPlayer);
            }
            rod = RodData.read(stack);
            if (rod == null || !stack.is(Items.FISHING_ROD)) {
                // Not one of our rods (the stasis totem is a totem and is handled by the mixin).
                return InteractionResult.PASS;
            }
            handle(serverPlayer, (ServerLevel) level, stack, rod);
        } catch (Throwable t) {
            Log.error("Rod use failed", t);
            if (rod == null) {
                return InteractionResult.PASS;
            }
        }
        // SUCCESS for every tagged rod so that vanilla fishing never runs for it.
        return InteractionResult.SUCCESS;
    }

    private static void handle(ServerPlayer player, ServerLevel level, ItemStack stack, RodData rod) {
        MinecraftServer server = level.getServer();
        UUID rodId = rod.rodId();

        long tick = server.getTickCount();
        Long last = LAST_USE.get(rodId);
        if (last != null && tick - last < Defaults.DEBOUNCE_TICKS) {
            return;
        }
        LAST_USE.put(rodId, tick);
        if (LAST_USE.size() > 4096) {
            LAST_USE.clear();
            LAST_USE.put(rodId, tick);
        }

        // A running wither cannon: using the rod again stops it (and consumes the rod).
        WitherCannonJob running = WitherCannonJob.get(rodId);
        if (running != null) {
            running.stop("Wither cannon stopped.");
            return;
        }

        RodType type = rod.type();
        if (type == RodType.STASIS) {
            StasisRod.use(player, level, stack, rod);
            return;
        }

        OrbitalConfig cfg = OrbitalConfig.get();
        Target target;
        FishingHook hook = null;

        if (cfg.targetingMode == OrbitalConfig.TargetingMode.RAYCAST) {
            target = raycastTarget(player, level, type, cfg.raycastRange);
            if (target == null) {
                Fx.actionBar(player, "No valid target within " + cfg.raycastRange + " blocks.", ChatFormatting.RED);
                return;
            }
        } else {
            boolean hadEntry = BobberTracker.hasEntry(rodId);
            hook = BobberTracker.find(server, rodId);
            if (hook == null) {
                if (hadEntry) {
                    Fx.actionBar(player, "Your old bobber is gone, casting a new one.", ChatFormatting.YELLOW);
                }
                if (BobberTracker.cast(player, level, rodId) == null) {
                    Fx.actionBar(player, "Could not cast the bobber here.", ChatFormatting.RED);
                }
                return;
            }
            target = bobberTarget(hook);
        }

        boolean fired = fire(player, rod, target);

        if (hook != null) {
            BobberTracker.release(server, rodId);
        }
        if (fired && !rod.infinite() && !keepsRodUntilStopped(type)) {
            stack.shrink(1);
        }
    }

    /** The wither cannon keeps its rod until the cannon stops. */
    private static boolean keepsRodUntilStopped(RodType type) {
        return type == RodType.WITHER;
    }

    private static boolean fire(ServerPlayer player, RodData rod, Target target) {
        switch (rod.type().kind()) {
            case STRIKE:
                return StrikeLauncher.launch(player, target.level(), target.pos(), rod);
            case HOOK:
                switch (rod.type()) {
                    case MAFIA:
                        return MafiaRod.fire(player, target);
                    case THORNS:
                        return ThornsRod.fire(player, target, rod);
                    case REDSTONE:
                        return RedstoneRod.fire(player, target);
                    default:
                        return false;
                }
            default:
                return false;
        }
    }

    private static Target bobberTarget(FishingHook hook) {
        ServerLevel hookLevel = (ServerLevel) hook.level();
        Entity hooked = hook.getHookedIn();
        Vec3 pos = hooked != null ? hooked.position() : hook.position();
        BlockPos block = BlockPos.containing(hook.getX(), hook.getY(), hook.getZ());
        return new Target(hookLevel, pos, hooked, block);
    }

    private static Target raycastTarget(ServerPlayer player, ServerLevel level, RodType type, double range) {
        if (type == RodType.MAFIA || type == RodType.THORNS) {
            Entity entity = Raycast.entityHit(player, range);
            if (entity == null) {
                return null;
            }
            return new Target(level, entity.position(), entity, entity.blockPosition());
        }
        Vec3 hit = Raycast.blockHit(player, range);
        if (hit == null) {
            return null;
        }
        return new Target(level, hit, null, BlockPos.containing(hit.x, hit.y, hit.z));
    }
}
