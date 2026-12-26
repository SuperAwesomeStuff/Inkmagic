package com.superawesomestuff.inkmagic.gametest;

import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.out;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** Drawing on a page in the hand, and casting from it. */
public class PageTests {
	@GameTest(maxTicks = 100)
	public void aPageWithAGapIsKeptAndThenCast(GameTestHelper helper) {
		ServerPlayer player = scribe(helper, 1, InkItems.FULL_PEN);
		Pages.save(player, page(spellWithGap()));
		ItemStack page = player.getMainHandItem();
		helper.assertTrue(page.has(InkItems.DRAWING), "The drawing should be on the page");
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(player.getMainHandItem() == page && !page.isEmpty(), "A page with a gap should be kept");
			Pages.finish(player, page);
			helper.succeedWhen(() -> helper.assertTrue(page.isEmpty(), "Casting should use the page up"));
		});
	}

	@GameTest(maxTicks = 100)
	public void closingTheRingCastsAtOnce(GameTestHelper helper) {
		ServerPlayer player = scribe(helper, 1, InkItems.FULL_PEN);
		Pages.save(player, page(Drawings.spell(Symbol.GLOW, out(Symbol.LANCE))));
		helper.succeedWhen(() -> helper.assertTrue(player.getInventory().countItem(InkItems.PAGE) == 0, "A page with a whole ring should go off"));
	}

	@GameTest
	public void drawingUsesInkAndRefillsFromABottle(GameTestHelper helper) {
		ServerPlayer player = scribe(helper, 3, 1);
		Pages.save(player, page(spellWithGap()));
		helper.assertTrue(player.getMainHandItem().getCount() == 3 && !player.getMainHandItem().has(InkItems.DRAWING), "A dry pen shouldn't draw");
		player.getInventory().setItem(9, new ItemStack(InkItems.INK_BOTTLE));
		Pages.save(player, page(spellWithGap()));
		float ink = player.getOffhandItem().get(InkItems.INK);
		helper.assertTrue(ink > InkItems.FULL_PEN / 2 && ink < InkItems.FULL_PEN, "The pen should be refilled and used: " + ink);
		helper.assertTrue(player.getInventory().countItem(InkItems.INK_BOTTLE) == 0 && player.getInventory().countItem(Items.GLASS_BOTTLE) == 1, "The bottle should be emptied");
		helper.assertTrue(player.getMainHandItem().getCount() == 1 && player.getMainHandItem().has(InkItems.DRAWING) && player.getInventory().countItem(InkItems.PAGE) == 3,
			"One page of the three should be drawn on and stay in the hand");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void closingTheRingCastsAPageFromAStack(GameTestHelper helper) {
		ServerPlayer player = scribe(helper, 3, InkItems.FULL_PEN);
		Pages.save(player, page(Drawings.spell(Symbol.GLOW, out(Symbol.LANCE))));
		helper.succeedWhen(() -> helper.assertTrue(player.getInventory().countItem(InkItems.PAGE) == 2, "The drawn page should go off and the other two stay"));
	}

	@GameTest(maxTicks = 100)
	public void theLatestDrawingIsReadEvenWhileAnotherIs(GameTestHelper helper) {
		ServerPlayer player = scribe(helper, 1, InkItems.FULL_PEN);
		Pages.save(player, page(spellWithGap()));
		Pages.save(player, page(Drawings.spell(Symbol.GALE, out(Symbol.LANCE))));
		helper.succeedWhen(() -> helper.assertTrue(player.getInventory().countItem(InkItems.PAGE) == 0, "The closed ring should go off"));
	}

	@GameTest(maxTicks = 100)
	public void thePageCanBeInTheOtherHand(GameTestHelper helper) {
		ServerPlayer player = scribe(helper, 2, InkItems.FULL_PEN);
		ItemStack pages = player.getMainHandItem();
		player.setItemInHand(InteractionHand.MAIN_HAND, player.getOffhandItem());
		player.setItemInHand(InteractionHand.OFF_HAND, pages);
		Pages.save(player, page(Drawings.spell(Symbol.GLOW, out(Symbol.LANCE))));
		helper.succeedWhen(() -> helper.assertTrue(player.getOffhandItem().isEmpty() && player.getInventory().countItem(InkItems.PAGE) == 1, "It should go off"));
	}

	@GameTest
	public void aPacketWithTooMuchInkIsRefused(GameTestHelper helper) {
		List<Dot> dots = new ArrayList<>();
		for (int i = 0; i < InkworkReader.MOST_DOTS_READ; i++) {
			dots.add(new Dot(i % 100, 5));
		}
		ByteBuf buffer = Unpooled.buffer();
		PageDrawing.STREAM_CODEC.encode(buffer, new PageDrawing(InkworkReader.VERSION, List.of(new Stroke(dots))));
		PageDrawing.STREAM_CODEC.decode(buffer);
		PageDrawing.STREAM_CODEC.encode(buffer, new PageDrawing(InkworkReader.VERSION, List.of(new Stroke(dots), new Stroke(dots))));
		try {
			PageDrawing.STREAM_CODEC.decode(buffer);
		} catch (DecoderException refused) {
			helper.succeed();
			return;
		}
		helper.fail("Two full strokes are too much for one page");
	}

	@GameTest
	public void spectatorsDrawNothing(GameTestHelper helper) {
		ServerPlayer player = equip((ServerPlayer) helper.makeMockServerPlayer(GameType.SPECTATOR), 1, InkItems.FULL_PEN);
		Pages.save(player, page(spellWithGap()));
		helper.assertTrue(!player.getMainHandItem().has(InkItems.DRAWING), "Spectators shouldn't draw");
		helper.succeed();
	}

	@GameTest
	public void withoutAPenNothingIsDrawn(GameTestHelper helper) {
		ServerPlayer player = scribe(helper, 1, InkItems.FULL_PEN);
		player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		Pages.save(player, page(spellWithGap()));
		helper.assertTrue(!player.getMainHandItem().has(InkItems.DRAWING), "Only a pen draws");
		helper.succeed();
	}

	@GameTest
	public void aDrawingSurvivesSaving(GameTestHelper helper) {
		PageDrawing page = page(spellWithGap());
		PageDrawing loaded = PageDrawing.CODEC.parse(JsonOps.INSTANCE, PageDrawing.CODEC.encodeStart(JsonOps.INSTANCE, page).getOrThrow()).getOrThrow();
		helper.assertTrue(InkworkReader.read(loaded.strokes()).getFirst().hearts().getFirst().symbol() == Symbol.GALE, "The spell should be the same");
		helper.assertTrue(PageDrawing.CODEC.encodeStart(JsonOps.INSTANCE, loaded).getOrThrow().equals(PageDrawing.CODEC.encodeStart(JsonOps.INSTANCE, page).getOrThrow()), "Saving twice should change nothing");
		helper.succeed();
	}

	private static ServerPlayer scribe(GameTestHelper helper, int pages, float ink) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return equip(player, pages, ink);
	}

	private static ServerPlayer equip(ServerPlayer player, int pages, float ink) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(InkItems.PAGE, pages));
		ItemStack pen = new ItemStack(InkItems.PEN);
		pen.set(InkItems.INK, ink);
		player.setItemInHand(InteractionHand.OFF_HAND, pen);
		return player;
	}

	private static List<Stroke> spellWithGap() {
		List<Stroke> strokes = new ArrayList<>(Drawings.spell(Symbol.GALE, out(Symbol.LANCE)));
		strokes.set(0, Drawings.ring(0.4).getFirst());
		return strokes;
	}

	/** Scales a test drawing, which is 200 wide, to a page. */
	private static PageDrawing page(List<Stroke> strokes) {
		float scale = PageDrawing.SIZE / 220F;
		return new PageDrawing(InkworkReader.VERSION, strokes.stream()
			.map(stroke -> new Stroke(stroke.dots().stream().map(dot -> new Dot((dot.x() + 10) * scale, (dot.y() + 10) * scale)).toList())).toList());
	}
}
