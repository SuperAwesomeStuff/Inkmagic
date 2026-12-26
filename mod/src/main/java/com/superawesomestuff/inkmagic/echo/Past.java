package com.superawesomestuff.inkmagic.echo;

import com.superawesomestuff.inkmagic.Inkmagic;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** The solid blocks that a world has lost lately, whatever took them. Forgotten when the world is closed. */
public final class Past {
	/** In ticks: one day. */
	private static final int REMEMBERED = 24000;
	/** The oldest go first. This many take about 2 MB. */
	private static final int MOST = 20000;
	private static final AttachmentType<Past> PAST = AttachmentRegistry.create(Inkmagic.id("past"));

	private record Lost(BlockState state, long at) {
	}

	/** By place, the latest loss last. */
	private final Long2ObjectLinkedOpenHashMap<Lost> lost = new Long2ObjectLinkedOpenHashMap<>();

	private Past() {
	}

	/** Loads this class, which registers it. */
	static void register() {
	}

	/** Runs for every block that changes anywhere, so it has to be quick. A piston that pulls back hasn't lost its head. */
	public static void changed(ServerLevel level, BlockPos pos, BlockState old, BlockState now) {
		if (now.canBeReplaced() && old.isSolid() && !old.hasBlockEntity() && !old.is(Blocks.PISTON_HEAD)) {
			Past past = level.getAttachedOrCreate(PAST, Past::new);
			past.lost.putAndMoveToLast(pos.asLong(), new Lost(old, level.getGameTime()));
			if (past.lost.size() > MOST) {
				past.lost.removeFirst();
			}
		}
	}

	/** What was last there, if it went less than a day ago. */
	public static @Nullable BlockState at(ServerLevel level, BlockPos pos) {
		Past past = level.getAttached(PAST);
		Lost lost = past == null ? null : past.lost.get(pos.asLong());
		return lost == null || level.getGameTime() - lost.at > REMEMBERED ? null : lost.state;
	}
}
