package com.superawesomestuff.inkmagic.client.gametest;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.client.copybook.CopybookScreen;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Forbidden;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** A player opens their copybook, picks a symbol and traces it. */
final class CopybookPlay {
	private static final Pixels.Colour INK = Pixels.exactly(0x2B2466), GUIDE = Pixels.exactly(0xCDBB8E), GOOD = Pixels.exactly(0x55FF55), ADVICE = Pixels.exactly(0x55FFFF), TEXT = Pixels.exactly(0xE8E0CC);

	private CopybookPlay() {
	}

	static void play(ClientGameTestContext context, TestServerContext server, String where) {
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			ItemStack leaves = new ItemStack(InkItems.SCORCHED_LEAF, Forbidden.HEARTS.size());
			player.setItemInHand(InteractionHand.MAIN_HAND, leaves);
			Forbidden.HEARTS.forEach(heart -> leaves.use(player.level(), player, InteractionHand.MAIN_HAND));
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(InkItems.COPYBOOK));
		});
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitForScreen(CopybookScreen.class);
		context.waitTicks(3);
		Pixels.shoot(context, "copybook-" + where).shows("the ring to trace", 300, GUIDE);

		// The smallest screen the game lays out for. All of the instructions have to fit.
		context.getInput().resizeWindow(1280, 960);
		context.waitTicks(3);
		Pixels.shoot(context, "copybook-small-" + where).shows("the instructions", 2000, TEXT);
		context.getInput().resizeWindow(1280, 720);
		context.waitTicks(3);

		for (Symbol heart : Forbidden.HEARTS) {
			String name = heart.name().toLowerCase(Locale.ROOT);
			context.clickScreenButton("inkmagic.symbol." + name);
			context.waitTicks(3);
			Pixels.shoot(context, "forbidden-" + name + "-" + where).shows("the shape to trace", 300, GUIDE).shows("what it does", 1000, TEXT);
		}
		context.clickScreenButton("inkmagic.symbol.ember");
		double[] sheet = context.computeOnClient(minecraft -> {
			CopybookScreen screen = (CopybookScreen) minecraft.gui.screen();
			double scale = minecraft.getWindow().getGuiScale();
			return new double[] {screen.sheetMiddleX() * scale, screen.sheetMiddleY() * scale, screen.sheetSize() * scale * 0.42};
		});
		List<Dot> ring = new ArrayList<>();
		for (int i = 0; i <= 40; i++) {
			double angle = Math.TAU * i / 40;
			ring.add(new Dot((float) Math.cos(angle), (float) Math.sin(angle)));
		}
		PagePlay.draw(context, new Stroke(ring), sheet[0], sheet[1], sheet[2]);
		Symbol.EMBER.shape.forEach(stroke -> PagePlay.draw(context, stroke, sheet[0], sheet[1], sheet[2] * 0.5 / 24));
		context.waitTicks(20);
		Pixels.shoot(context, "practice-" + where).shows("the ink", 1000, INK).shows("how neat it is", 50, GOOD).shows("what to do next", 50, ADVICE);
		context.setScreen(() -> null);
		server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		context.waitTicks(3);
	}
}
