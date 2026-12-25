package com.superawesomestuff.inkmagic.client.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/**
 * A player in a world with the mod sees what the server puts there. {@link ServerPlayClientTest} and
 * {@link SingleplayerPlayClientTest} run it. Add a play like this one for each system.
 */
final class WorldPlay {
	/** Magenta concrete in any light. The only other magenta is a little text in pop-ups. */
	private static final Pixels.Colour MAGENTA = (r, g, b) -> r > 60 && r > g * 2 && b > g * 2;

	private WorldPlay() {
	}

	static void play(ClientGameTestContext context, TestServerContext server, String where) {
		server.runCommand("time set noon");
		server.runCommand("gamerule advance_time false");
		server.runCommand("weather clear");
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0, 0);
			BlockPos middle = player.blockPosition().south(4).above();
			for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, -1, 0), middle.offset(1, 1, 0))) {
				player.level().setBlockAndUpdate(pos, Blocks.CONCRETE.magenta().defaultBlockState());
			}
		});
		context.waitTicks(5);
		Pixels.shoot(context, "world-" + where).shows("the magenta wall", 50_000, MAGENTA);
	}
}
