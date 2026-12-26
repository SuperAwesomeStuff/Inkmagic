package com.superawesomestuff.inkmagic.client.gametest;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.charm.Charm;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A player jumps in mid-air with a gale on their boots. */
final class CharmPlay {
	private CharmPlay() {
	}

	static void play(ClientGameTestContext context, TestServerContext server, String where) {
		List<Stroke> strokes = new ArrayList<>();
		List<Dot> ring = new ArrayList<>();
		for (int i = 0; i <= 60; i++) {
			double angle = (Math.TAU - 0.4) * i / 60;
			ring.add(new Dot((float) (2047 + 2000 * Math.cos(angle)), (float) (2047 + 2000 * Math.sin(angle))));
		}
		strokes.add(new Stroke(ring));
		Symbol.GALE.shape.forEach(stroke -> strokes.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(2047 + dot.x() * 42, 2047 + dot.y() * 42)).toList())));
		double plain = jumpTwice(context);
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
			boots.set(InkItems.CHARM, new Charm(new PageDrawing(InkworkReader.VERSION, strokes), 0));
			player.setItemSlot(EquipmentSlot.FEET, boots);
		});
		context.waitTicks(10);
		double charmed = jumpTwice(context);
		if (plain > 1.4 || charmed < plain + 1) {
			throw new AssertionError("A second jump should only work with the charm: " + plain + " blocks high without and " + charmed + " with it (" + where + ")");
		}
		server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY));
		context.waitTicks(40);
	}

	/** Returns how high the player got. */
	private static double jumpTwice(ClientGameTestContext context) {
		double ground = height(context), highest = ground;
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		for (int i = 0; i < 40; i++) {
			context.waitTick();
			highest = Math.max(highest, height(context));
			if (i == 5) {
				context.getInput().holdKeyFor(options -> options.keyJump, 2);
			}
		}
		return highest - ground;
	}

	private static double height(ClientGameTestContext context) {
		return context.computeOnClient(minecraft -> minecraft.player.getY());
	}
}
