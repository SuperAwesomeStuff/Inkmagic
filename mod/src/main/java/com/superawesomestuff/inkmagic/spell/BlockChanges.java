package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.Rules;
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
 * The only way magic changes blocks. It changes nothing the caster couldn't change by hand, and only so many blocks each
 * time the spell acts.
 */
public final class BlockChanges {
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
		if (this.left <= 0 || this.caster == null || !this.level.getGameRules().get(Rules.BLOCK_CHANGES) || !this.level.isLoaded(pos) || unbreakable || old.hasBlockEntity()) {
			return false;
		}
		// Refusals count too, or a spell in a claim would ask thousands of times.
		this.left--;
		// Not AFTER: other mods answer it with what the tool in the player's hand does, and no tool did this.
		return mayChange(this.caster, pos) && change.getAsBoolean();
	}

	/** Asks claim mods too, as if the player was about to break the block by hand. */
	public static boolean mayChange(ServerPlayer player, BlockPos pos) {
		ServerLevel level = player.level();
		if (!player.mayBuild() || !level.mayInteract(player, pos)) {
			return false;
		}
		BlockState state = level.getBlockState(pos);
		if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, null)) {
			PlayerBlockBreakEvents.CANCELED.invoker().onBlockBreakCanceled(level, player, pos, state, null);
			return false;
		}
		return true;
	}
}
