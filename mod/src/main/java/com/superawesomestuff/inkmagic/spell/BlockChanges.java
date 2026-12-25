package com.superawesomestuff.inkmagic.spell;

import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The only way a spell changes blocks. It changes nothing the caster couldn't change by hand, and only so many blocks each
 * time the spell acts.
 */
final class BlockChanges {
	private final ServerLevel level;
	private final @Nullable ServerPlayer caster;
	private int left;

	BlockChanges(ServerLevel level, @Nullable ServerPlayer caster, int most) {
		this.level = level;
		this.caster = caster;
		this.left = most;
	}

	/** Puts a block where there is only air, a plant or a fluid. */
	boolean fill(BlockPos pos, BlockState state) {
		BlockState old = this.level.getBlockState(pos);
		return old != state && old.canBeReplaced() && state.canSurvive(this.level, pos) && this.change(pos, old, () -> this.level.setBlockAndUpdate(pos, state));
	}

	/** Turns a block without contents into another, such as water into ice. */
	boolean turn(BlockPos pos, BlockState state) {
		BlockState old = this.level.getBlockState(pos);
		return old != state && this.change(pos, old, () -> this.level.setBlock(pos, state, Block.UPDATE_ALL));
	}

	/** Breaks a block and drops what it drops. */
	boolean breakUp(BlockPos pos, float hardest) {
		BlockState old = this.level.getBlockState(pos);
		return !old.isAir() && old.getDestroySpeed(this.level, pos) <= hardest && this.change(pos, old, () -> this.level.destroyBlock(pos, true, this.caster));
	}

	/** Runs something else that changes the block, such as bone meal, if the caster may. */
	boolean change(BlockPos pos, BlockState old, BooleanSupplier change) {
		// Light has the hardness of bedrock, but players place and break it with nothing in the way.
		boolean unbreakable = old.getDestroySpeed(this.level, pos) < 0 && !old.is(Blocks.LIGHT);
		if (this.left <= 0 || this.caster == null || !this.level.isLoaded(pos) || unbreakable || old.hasBlockEntity()) {
			return false;
		}
		// Refusals count too, or a spell in a claim would ask thousands of times.
		this.left--;
		if (!this.caster.mayBuild() || !this.level.mayInteract(this.caster, pos)) {
			return false;
		}
		if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(this.level, this.caster, pos, old, null)) {
			PlayerBlockBreakEvents.CANCELED.invoker().onBlockBreakCanceled(this.level, this.caster, pos, old, null);
			return false;
		}
		boolean changed = change.getAsBoolean();
		if (changed) {
			PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(this.level, this.caster, pos, old, null);
		}
		return changed;
	}
}
