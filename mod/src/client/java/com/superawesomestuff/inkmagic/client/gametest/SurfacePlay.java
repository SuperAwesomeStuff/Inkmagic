package com.superawesomestuff.inkmagic.client.gametest;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.surface.InkworkEntity;
import com.superawesomestuff.inkmagic.surface.Surface;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A player draws a spell on a wall by looking along its lines, sees it work, and rubs part of it out. Then it rains. */
final class SurfacePlay {
	private static final Pixels.Colour INK = (r, g, b) -> r < 0x40 && g < 0x40 && b > r * 1.5 && b > 0x30;
	/** Lines while a glow heart works, at any point of their breathing. Sparks are a purer white. */
	private static final Pixels.Colour LIT = (r, g, b) -> r > 248 && g > 230 && r - b >= 35 && r - b <= 85;

	private SurfacePlay() {
	}

	static void play(ClientGameTestContext context, TestServerContext server, String where) {
		Surface wall = server.computeOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			ItemStack pen = new ItemStack(InkItems.PEN);
			pen.set(InkItems.INK, InkItems.FULL_PEN);
			player.setItemInHand(InteractionHand.MAIN_HAND, pen);
			BlockPos middle = player.blockPosition().south(3).above();
			for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, -1, 0), middle.offset(3, 3, 0))) {
				player.level().setBlockAndUpdate(pos, Blocks.CONCRETE.lightGray().defaultBlockState());
			}
			return new Surface(middle, Direction.NORTH);
		});
		context.waitTicks(5);
		List<Dot> ring = new ArrayList<>();
		for (int i = 0; i <= 40; i++) {
			double angle = (Math.TAU - 0.5) * i / 40;
			ring.add(new Dot((float) Math.cos(angle), (float) Math.sin(angle)));
		}
		Symbol.GLOW.shape.forEach(stroke -> draw(context, wall, stroke, 0, 0, 0.5 / 24));
		Symbol.LOFT.shape.forEach(stroke -> draw(context, wall, stroke, 0, -0.68, 0.3 / 24));
		draw(context, wall, new Stroke(ring), 0, 0, 1);
		context.waitTicks(15);
		Pixels.shoot(context, "surface-open-" + where).shows("the ink", 2000, INK);
		check(server, wall, 0, "An open ring should wait");

		draw(context, wall, new Stroke(List.of(ring.getLast(), new Dot(0.97F, -0.22F), ring.getFirst())), 0, 0, 1);
		context.waitTicks(20);
		Pixels.shoot(context, "surface-working-" + where).shows("the light of the spell", 5000, LIT).hides("the ink under the light", 150, INK);
		check(server, wall, 0xFFE99A, "Closing the ring should set it off");

		look(context, wall, -1, 0);
		context.getInput().holdKeyFor(options -> options.keyAttack, 5);
		context.waitTicks(15);
		Pixels.shoot(context, "surface-rubbed-" + where).shows("the ink", 2000, INK);
		check(server, wall, 0, "Rubbing out part of the ring should stop it");

		int dry = dots(server, wall);
		server.runCommand("weather rain");
		int wet = dry;
		for (int i = 0; i < 20 && wet >= dry * 0.9; i++) {
			context.waitTicks(100);
			wet = dots(server, wall);
		}
		if (wet >= dry * 0.9) {
			throw new AssertionError("Rain should wash some ink off, not leave " + wet + " of " + dry + " dots");
		}
		server.runCommand("weather clear");
		server.runOnServer(s -> {
			drawings(s.getPlayerList().getPlayers().getFirst(), wall).forEach(InkworkEntity::discard);
			s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		context.waitTicks(5);
	}

	private static List<InkworkEntity> drawings(ServerPlayer player, Surface wall) {
		return player.level().getEntitiesOfClass(InkworkEntity.class, new AABB(wall.origin()).inflate(4));
	}

	private static int dots(TestServerContext server, Surface wall) {
		return server.computeOnServer(s -> drawings(s.getPlayerList().getPlayers().getFirst(), wall).stream()
			.flatMap(inkwork -> inkwork.strokes().stream()).mapToInt(stroke -> stroke.dots().size()).sum());
	}

	private static void check(TestServerContext server, Surface wall, int glow, String message) {
		List<Integer> glows = server.computeOnServer(s -> drawings(s.getPlayerList().getPlayers().getFirst(), wall).stream().map(InkworkEntity::glow).toList());
		if (!glows.equals(List.of(glow))) {
			throw new AssertionError(message + ". There should be one drawing with a glow of " + glow + ", not " + glows);
		}
	}

	private static void draw(ClientGameTestContext context, Surface wall, Stroke stroke, double x, double y, double scale) {
		for (int i = 0; i < stroke.dots().size(); i++) {
			Dot dot = stroke.dots().get(i);
			look(context, wall, x + dot.x() * scale, y + dot.y() * scale);
			if (i == 0) {
				context.getInput().holdKey(options -> options.keyUse);
			}
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(2);
	}

	/** At a place on the ring, whose radius is 1 block and which sits half a block above the middle of the wall's first block. */
	private static void look(ClientGameTestContext context, Surface wall, double x, double y) {
		Vec3 at = wall.toWorld(new Dot((float) (0.5 + x), (float) y));
		context.runOnClient(minecraft -> {
			Vec3 to = at.subtract(minecraft.player.getEyePosition());
			minecraft.player.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
			minecraft.player.setXRot((float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
		});
	}
}
