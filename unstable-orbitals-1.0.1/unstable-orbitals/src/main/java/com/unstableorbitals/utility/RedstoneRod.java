package com.unstableorbitals.utility;

import com.unstableorbitals.rod.Target;
import com.unstableorbitals.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Redstone rod: triggers a button, lever, pressure plate, tripwire hook, door, trapdoor or fence gate
 * on or next to the target as if the player had used it.
 */
public final class RedstoneRod {
    private RedstoneRod() {}

    /** @return true when something was triggered (the rod is then consumed). */
    public static boolean fire(ServerPlayer user, Target target) {
        ServerLevel level = target.level();
        BlockPos found = find(level, target);
        if (found == null) {
            Fx.actionBar(user, "Redstone rod: nothing to trigger here.", ChatFormatting.RED);
            return false;
        }
        BlockState state = level.getBlockState(found);

        if (state.is(BlockTags.PRESSURE_PLATES)) {
            BlockState powered = state;
            if (state.hasProperty(BlockStateProperties.POWERED)) {
                powered = state.setValue(BlockStateProperties.POWERED, true);
            } else if (state.hasProperty(BlockStateProperties.POWER)) {
                powered = state.setValue(BlockStateProperties.POWER, 15);
            }
            level.setBlock(found, powered, 3);
            level.updateNeighborsAt(found, state.getBlock());
            level.updateNeighborsAt(found.below(), state.getBlock());
            // The plate's own scheduled tick releases it again once nothing stands on it.
            level.scheduleTick(found, state.getBlock(), state.is(BlockTags.WOODEN_PRESSURE_PLATES) ? 30 : 20);
            level.playSound(null, found, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS, 0.3F, 0.6F);
            return true;
        }

        if (state.is(Blocks.TRIPWIRE_HOOK)) {
            if (state.hasProperty(BlockStateProperties.POWERED)) {
                level.setBlock(found, state.setValue(BlockStateProperties.POWERED, true), 3);
            }
            level.updateNeighborsAt(found, state.getBlock());
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                level.updateNeighborsAt(found.relative(facing.getOpposite()), state.getBlock());
            }
            level.scheduleTick(found, state.getBlock(), 10);
            level.playSound(null, found, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 0.4F, 0.6F);
            return true;
        }

        // Buttons, levers, doors, trapdoors, fence gates: use the block exactly like a player click.
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(found), Direction.UP, found, false);
        InteractionResult result = state.useWithoutItem(level, user, hit);
        return result.consumesAction();
    }

    private static boolean triggerable(BlockState state) {
        return state.is(BlockTags.BUTTONS)
                || state.is(Blocks.LEVER)
                || state.is(BlockTags.PRESSURE_PLATES)
                || state.is(Blocks.TRIPWIRE_HOOK)
                || state.is(BlockTags.DOORS)
                || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.FENCE_GATES);
    }

    /** The closest triggerable block in the 3x3x3 cube around the target (buttons and plates have no collision, so the bobber slips into them). */
    private static BlockPos find(ServerLevel level, Target target) {
        BlockPos center = target.block() != null ? target.block()
                : BlockPos.containing(target.pos().x, target.pos().y, target.pos().z);
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            BlockState state = level.getBlockState(pos);
            if (!triggerable(state)) {
                continue;
            }
            double d = Vec3.atCenterOf(pos).distanceToSqr(target.pos());
            if (d < bestDistance) {
                bestDistance = d;
                best = pos.immutable();
            }
        }
        return best;
    }
}
