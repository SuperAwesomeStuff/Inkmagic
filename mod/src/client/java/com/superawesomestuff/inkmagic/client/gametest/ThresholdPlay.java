package com.superawesomestuff.inkmagic.client.gametest;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.surface.InkworkEntity;
import com.superawesomestuff.inkmagic.surface.Surface;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A player crouches in one ring and stands in another. */
final class ThresholdPlay {
	/** The light of the rings, at any point of their breathing. */
	private static final Pixels.Colour LIT = (r, g, b) -> b > 240 && g > 110 && g < 205 && r > g && r - g < 40;
	private static final int APART = 9;

	private ThresholdPlay() {
	}

	static void play(ClientGameTestContext context, TestServerContext server, String where) {
		BlockPos start = server.computeOnServer(s -> {
			ServerPlayer player = player(s);
			BlockPos floor = player.blockPosition().below();
			for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-3, 0, -3), floor.offset(3, 0, APART + 3))) {
				player.level().setBlockAndUpdate(pos, Blocks.DEEPSLATE_TILES.defaultBlockState());
			}
			ItemStack pen = new ItemStack(InkItems.PEN);
			pen.set(InkItems.INK, InkItems.FULL_PEN);
			player.setItemInHand(InteractionHand.MAIN_HAND, pen);
			for (int away : new int[] {APART, 0}) {
				BlockPos middle = floor.south(away);
				player.snapTo(Vec3.atBottomCenterOf(middle.above()));
				lines().forEach(line -> Surfaces.draw(player, new Surface(middle, Direction.UP), line, false));
			}
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			player.connection.teleport(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, 0, 35);
			return floor;
		});
		context.waitTicks(40);
		check(context, server, start, 2, 0);
		Pixels.shoot(context, "threshold-" + where).shows("the light of the rings", 1000, LIT);
		context.getInput().holdKeyFor(options -> options.keyShift, 45);
		context.waitTicks(10);
		check(context, server, start, 0, APART);
		Pixels.shoot(context, "threshold-through-" + where).hides("the light of the rings", 100, LIT);
		server.runOnServer(s -> player(s).connection.teleport(start.getX() + 0.5, start.getY() + 1, start.getZ() + 0.5, 0, 0));
		context.waitTicks(5);
	}

	private static void check(ClientGameTestContext context, TestServerContext server, BlockPos start, int rings, int away) {
		int left = server.computeOnServer(s -> player(s).level().getEntitiesOfClass(InkworkEntity.class, new AABB(start).inflate(20)).size());
		double at = context.computeOnClient(minecraft -> minecraft.player.getZ()) - start.getZ() - 0.5;
		if (left != rings || Math.abs(at - away) > 1) {
			throw new AssertionError("There should be " + rings + " rings and not " + left + ", and the player should be " + away + " blocks along and not " + at);
		}
	}

	private static List<Stroke> lines() {
		List<Stroke> lines = new ArrayList<>();
		for (Stroke stroke : Symbol.THRESHOLD.shape) {
			lines.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(0.5F + dot.x() / 24, 0.5F + dot.y() / 24)).toList()));
		}
		List<Dot> ring = new ArrayList<>();
		for (int i = 0; i <= 41; i++) {
			ring.add(new Dot((float) (0.5 + 1.2 * Math.cos(Math.TAU * i / 40)), (float) (0.5 + 1.2 * Math.sin(Math.TAU * i / 40))));
		}
		lines.add(new Stroke(ring));
		return lines;
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
