package com.superawesomestuff.inkmagic.client.gametest;

import com.superawesomestuff.inkmagic.echo.EchoBlock;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Part of a wall is lost, and Yore brings back its echo for a while. */
final class EchoPlay {
	/** The magenta part of the wall, or its echo with the wall behind showing through. */
	private static final Pixels.Colour MAGENTA = (r, g, b) -> r > 60 && r > g * 1.3 && b > g * 1.1;

	private EchoPlay() {
	}

	static void play(ClientGameTestContext context, TestServerContext server, String where) {
		BlockPos middle = server.computeOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0, 0);
			ServerLevel level = player.level();
			BlockPos wall = player.blockPosition().south(4).above();
			for (BlockPos pos : BlockPos.betweenClosed(wall.offset(-4, -1, 3), wall.offset(4, 4, 3))) {
				level.setBlockAndUpdate(pos, Blocks.CONCRETE.lightGray().defaultBlockState());
			}
			for (BlockPos pos : BlockPos.betweenClosed(wall.offset(-3, -1, 0), wall.offset(3, 2, 0))) {
				level.setBlockAndUpdate(pos, Blocks.STONE_BRICKS.defaultBlockState());
			}
			// One of everything that is drawn in its own way: a full block, tinted, with holes, see-through, and in parts.
			List<Block> kinds = List.of(Blocks.GRASS_BLOCK, Blocks.OAK_LEAVES, Blocks.GLASS, Blocks.OAK_STAIRS, Blocks.OAK_FENCE, Blocks.DIAMOND_ORE);
			for (int i = 0; i < 9; i++) {
				BlockPos pos = wall.offset(i % 3 - 1, i / 3 - 1, 0);
				level.setBlockAndUpdate(pos, (i < 3 ? Blocks.CONCRETE.magenta() : kinds.get(i - 3)).defaultBlockState());
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}
			return wall;
		});
		context.waitTicks(150); // Until no pop-up covers it.
		Pixels.shoot(context, "echo-lost-" + where).hides("what was lost", 100, MAGENTA);
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			Casting.cast(new Spell(List.of(Symbol.YORE), Map.of(Symbol.LANCE, 1F, Symbol.BLOOM, 1F), 3, 1, 30, 0, 0), Origin.inHand(player));
		});
		context.waitTicks(40);
		Pixels.shoot(context, "echo-back-" + where).shows("the echo of what was lost", 20_000, MAGENTA);
		context.waitTicks(270);
		Pixels.shoot(context, "echo-gone-" + where).hides("what wore off", 100, MAGENTA);
		server.runOnServer(s -> {
			ServerLevel level = s.getPlayerList().getPlayers().getFirst().level();
			for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-4, -1, 0), middle.offset(4, 4, 3))) {
				if (level.getBlockState(pos).is(EchoBlock.ECHO)) {
					throw new AssertionError("There's still an echo at " + pos);
				}
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}
		});
		context.waitTicks(5);
	}
}
