package com.superawesomestuff.inkmagic.client.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.client.page.PageScreen;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** A player draws a spell on a page with the mouse, keeps it, and casts it. */
final class PagePlay {
	private static final Pixels.Colour INK = Pixels.exactly(0x2B2466);

	private static final double RADIUS = 250;

	private PagePlay() {
	}

	static void play(ClientGameTestContext context, TestServerContext server, String where) {
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(InkItems.PAGE));
			ItemStack pen = new ItemStack(InkItems.PEN);
			pen.set(InkItems.INK, InkItems.FULL_PEN);
			player.setItemInHand(InteractionHand.OFF_HAND, pen);
		});
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitForScreen(PageScreen.class);

		// An open ring with a heart of ember and two lances, in window pixels around the middle of the page.
		List<Dot> ring = new ArrayList<>();
		for (int i = 0; i <= 40; i++) {
			double angle = (Math.TAU - 0.4) * i / 40;
			ring.add(new Dot((float) Math.cos(angle), (float) Math.sin(angle)));
		}
		draw(context, new Stroke(ring), 640, 300, RADIUS);
		Symbol.EMBER.shape.forEach(stroke -> draw(context, stroke, 640, 300, RADIUS * 0.5 / 24));
		Symbol.LANCE.shape.forEach(stroke -> draw(context, stroke, 640, 300 - 0.68 * RADIUS, RADIUS * 0.3 / 24));
		Pixels.shoot(context, "page-" + where).shows("the ink", 1500, INK);

		context.clickScreenButton("gui.done");
		context.waitTicks(10);
		check(server, player -> player.getMainHandItem().has(InkItems.DRAWING), "The page should be saved on the server");
		server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY));
		context.getInput().pressKey(options -> options.keyInventory);
		context.waitForScreen(InventoryScreen.class);
		// Over the first slot of the hotbar.
		context.getInput().setCursorPos(422, 562);
		context.waitTicks(5);
		Pixels.shoot(context, "tooltip-" + where).shows("the picture of the drawing", 300, INK);
		context.setScreen(() -> null);
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(4);
		Pixels.shoot(context, "cast-" + where).shows("the drawing in the air", 400, 440, 160, 840, 560, (r, g, b) -> r > 230 && g > 150 && g < 225 && Math.abs(g - b) < 35);
		context.waitTicks(20);
		check(server, player -> !player.getMainHandItem().is(InkItems.PAGE), "Using the page should cast it and use it up");
	}

	private static void check(TestServerContext server, Predicate<ServerPlayer> check, String message) {
		if (!server.computeOnServer(s -> check.test(s.getPlayerList().getPlayers().getFirst()))) {
			throw new AssertionError(message);
		}
	}

	/** With the mouse, around a place in window pixels. */
	static void draw(ClientGameTestContext context, Stroke stroke, double x, double y, double scale) {
		for (int i = 0; i < stroke.dots().size(); i++) {
			Dot dot = stroke.dots().get(i);
			context.getInput().setCursorPos(x + dot.x() * scale, y + dot.y() * scale);
			if (i == 0) {
				context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			}
			context.waitTick();
		}
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
	}
}
