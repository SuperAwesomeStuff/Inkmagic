package com.superawesomestuff.inkmagic.gametest;

import com.mojang.authlib.GameProfile;
import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.charm.Charm;
import com.superawesomestuff.inkmagic.page.Flare;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What players see of a page or a charm: the drawing that lights up, and the picture in its tooltip. */
public class FlareTests {
	/** Someone whose game we can listen in on. */
	private record Watcher(GameTestHelper helper, ServerPlayer player, EmbeddedChannel channel) {
		static Watcher at(GameTestHelper helper, Vec3 at) {
			CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
			ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
			Connection connection = new Connection(PacketFlow.SERVERBOUND);
			EmbeddedChannel channel = new EmbeddedChannel(connection);
			helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
			player.setGameMode(GameType.SURVIVAL);
			player.snapTo(helper.absoluteVec(at), 0, 0);
			return new Watcher(helper, player, channel);
		}

		/** Without those of the tests around this one. */
		List<Flare> flares() {
			this.channel.runPendingTasks();
			return this.channel.outboundMessages().stream().filter(ClientboundCustomPayloadPacket.class::isInstance).map(packet -> ((ClientboundCustomPayloadPacket) packet).payload())
				.filter(Flare.class::isInstance).map(Flare.class::cast).filter(flare -> this.helper.getBounds().inflate(1).contains(flare.at())).toList();
		}
	}

	@GameTest(maxTicks = 200)
	public void aCastPageLightsUpForThoseNear(GameTestHelper helper) {
		Watcher caster = Watcher.at(helper, new Vec3(4.5, 2, 4.5)), near = Watcher.at(helper, new Vec3(4.5, 2, 30)), far = Watcher.at(helper, new Vec3(4.5, 2, 60));
		save(caster.player, Drawings.spell(Symbol.GLOW));
		helper.startSequence().thenWaitUntil(() -> helper.assertTrue(caster.flares().size() == 1, "The caster should see it")).thenExecute(() -> {
			Flare flare = caster.flares().getFirst();
			helper.assertTrue(near.flares().equals(List.of(flare)), "So should someone near");
			helper.assertTrue(far.flares().isEmpty(), "But nobody far away");
			helper.assertTrue(flare.colour() == 0xFFE99A, "It should have the colour of glow, not " + Integer.toHexString(flare.colour()));
			List.of(caster, near, far).forEach(any -> any.player.discard());
		}).thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void aPageThatDoesNothingStaysDark(GameTestHelper helper) {
		Watcher caster = Watcher.at(helper, new Vec3(4.5, 2, 4.5));
		save(caster.player, Drawings.spell(Symbol.THRESHOLD));
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(caster.flares().isEmpty(), "It leads nowhere, so it isn't cast");
			caster.player.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void aFullPageIsThinnedOut(GameTestHelper helper) {
		Watcher caster = Watcher.at(helper, new Vec3(4.5, 2, 4.5));
		List<Stroke> strokes = Drawings.spell(Symbol.GLOW).stream().map(stroke -> new Stroke(IntStream.range(0, stroke.dots().size() * 15).mapToObj(i -> between(stroke, i / 15F)).toList())).toList();
		int before = strokes.stream().mapToInt(stroke -> stroke.dots().size()).sum();
		save(caster.player, strokes);
		helper.startSequence().thenWaitUntil(() -> helper.assertTrue(caster.flares().size() == 1, "The caster should see it")).thenExecute(() -> {
			PageDrawing shown = caster.flares().getFirst().drawing();
			helper.assertTrue(before > 1000 && shown.dots() < 750 && shown.strokes().size() == strokes.size(), before + " dots should become a few hundred in as many lines, not " + shown.dots() + " in " + shown.strokes().size());
			caster.player.discard();
		}).thenSucceed();
	}

	/** Looking straight up is no different from looking nearly straight up. */
	@GameTest(maxTicks = 200)
	public void aToolsDrawingStaysTheRightWayUp(GameTestHelper helper) {
		Watcher digger = Watcher.at(helper, new Vec3(4.5, 2, 4.5));
		ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
		pick.set(InkItems.CHARM, new Charm(PageTests.page(Drawings.spell(Symbol.GLOW)), 0));
		digger.player.setItemInHand(InteractionHand.MAIN_HAND, pick);
		BlockPos above = new BlockPos(4, 5, 4);
		dig(helper, digger.player, above, -75);
		helper.startSequence().thenWaitUntil(() -> helper.assertTrue(digger.flares().size() == 1, "The pickaxe should cast")).thenIdle(10).thenExecute(() -> dig(helper, digger.player, above, -89))
			.thenWaitUntil(() -> helper.assertTrue(digger.flares().size() == 2, "The pickaxe should cast again")).thenExecute(() -> {
				Vec3 slanted = digger.flares().getFirst().down(), straight = digger.flares().getLast().down();
				helper.assertTrue(slanted.dot(straight) > 0.9, "The drawing should hardly turn, but its bottom went from " + slanted + " to " + straight);
				digger.player.discard();
			}).thenSucceed();
	}

	@GameTest
	public void tooltipsShowTheDrawingUnlessTheyAreHidden(GameTestHelper helper) {
		ItemStack page = new ItemStack(InkItems.PAGE), boots = new ItemStack(Items.IRON_BOOTS);
		helper.assertTrue(page.getTooltipImage().isEmpty() && boots.getTooltipImage().isEmpty(), "Nothing is drawn on them");
		page.set(InkItems.DRAWING, PageTests.page(Drawings.spell(Symbol.GLOW)));
		boots.set(InkItems.CHARM, new Charm(PageTests.page(Drawings.spell(Symbol.GLOW)), 0));
		for (ItemStack drawn : List.of(page, boots)) {
			helper.assertTrue(drawn.getTooltipImage().isPresent(), drawn + " should show its drawing");
			drawn.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(false, true, new LinkedHashSet<>()));
			helper.assertTrue(drawn.getTooltipImage().isEmpty(), drawn + " has no tooltip to show it in");
		}
		helper.succeed();
	}

	private static void dig(GameTestHelper helper, ServerPlayer player, BlockPos pos, float pitch) {
		helper.setBlock(pos, Blocks.STONE);
		player.setXRot(pitch);
		player.gameMode.destroyBlock(helper.absolutePos(pos));
	}

	private static Dot between(Stroke stroke, float at) {
		Dot from = stroke.dots().get((int) at), to = stroke.dots().get(Math.min((int) at + 1, stroke.dots().size() - 1));
		float part = at - (int) at;
		return new Dot(from.x() + (to.x() - from.x()) * part, from.y() + (to.y() - from.y()) * part);
	}

	private static void save(ServerPlayer player, List<Stroke> strokes) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(InkItems.PAGE));
		player.setItemInHand(InteractionHand.OFF_HAND, SurfaceTests.pen());
		Pages.save(player, PageTests.page(strokes));
	}
}
