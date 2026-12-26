package com.superawesomestuff.inkmagic.gametest;

import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.in;
import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.out;

import com.mojang.serialization.JsonOps;
import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.surface.InkworkEntity;
import com.superawesomestuff.inkmagic.threshold.Thresholds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Rings that become one place. */
public class ThresholdTests {
	/** Of two rings on the floor that {@link SurfaceTests#floor} builds, whose radius is 1. */
	private static final BlockPos HERE = new BlockPos(2, 1, 2), THERE = new BlockPos(6, 1, 6);
	private static final Vec3 UP = new Vec3(0, 1, 0);

	@GameTest(maxTicks = 600)
	public void crouchingInARingLeadsToItsMatchAndBurnsBoth(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		draw(helper, player, HERE, out(Symbol.LANCE));
		draw(helper, player, THERE, out(Symbol.LANCE), out(Symbol.LANCE));
		whenBothWork(helper, () -> {
			stand(helper, player, HERE);
			Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(2.9, 2, 2.5));
			Entity near = item(helper, Items.APPLE, new Vec3(2.5, 2, 1.6)), outside = item(helper, Items.BREAD, new Vec3(2.5, 2, 1.2));
			Entity stand = helper.spawn(EntityTypes.ARMOR_STAND, new Vec3(2.1, 2, 2.5));
			helper.runAfterDelay(15, () -> {
				helper.assertTrue(isAt(helper, player, HERE), "Standing in it isn't enough");
				player.setShiftKeyDown(true);
			});
			helper.startSequence().thenIdle(30).thenExecute(() -> helper.assertTrue(isAt(helper, player, HERE), "Crouching for a moment isn't enough")).thenWaitUntil(() -> helper.assertTrue(isAt(helper, player, THERE), "The player should be at the other ring")).thenExecute(() -> {
				helper.assertTrue(isAt(helper, pig, THERE), "The pig should come along");
				helper.assertTrue(isAt(helper, near, THERE), "What lies near the edge should come too");
				helper.assertTrue(!isAt(helper, outside, THERE), "What lies outside shouldn't");
				helper.assertTrue(isAt(helper, stand, HERE), "Magic doesn't move armour stands");
				helper.assertTrue(SurfaceTests.drawings(helper).isEmpty(), "Both rings should have burnt away");
				player.discard();
			}).thenSucceed();
		});
	}

	@GameTest(maxTicks = 600)
	public void whoeverCrouchedToDrawItStays(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		draw(helper, player, HERE);
		draw(helper, player, THERE);
		stand(helper, player, HERE);
		player.setShiftKeyDown(true);
		whenBothWork(helper, () -> helper.runAfterDelay(60, () -> {
			helper.assertTrue(isAt(helper, player, HERE) && SurfaceTests.drawings(helper).size() == 2, "They have to stand up first");
			player.discard();
			helper.succeed();
		}));
	}

	@GameTest(maxTicks = 600)
	public void whoeverOnlyStandsInTheRingStays(GameTestHelper helper) {
		ServerPlayer player = scribe(helper), friend = helper.makeMockServerPlayerInLevel();
		draw(helper, player, HERE);
		draw(helper, player, THERE);
		whenBothWork(helper, () -> {
			stand(helper, player, HERE);
			friend.snapTo(helper.absoluteVec(new Vec3(2.9, 2, 2.5)));
			helper.runAfterDelay(15, () -> player.setShiftKeyDown(true));
			helper.startSequence().thenWaitUntil(() -> helper.assertTrue(isAt(helper, player, THERE), "Whoever crouches should go")).thenExecute(() -> {
				helper.assertTrue(isAt(helper, friend, HERE), "Whoever stands should stay");
				player.discard();
				friend.discard();
			}).thenSucceed();
		});
	}

	/** Or the world would wait forever for a drawing that's gone. */
	@GameTest(maxTicks = 600)
	public void twoRingsOfOneDrawingBurnOnce(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		BlockPos beside = new BlockPos(5, 1, 2);
		draw(helper, player, HERE);
		draw(helper, player, beside);
		SurfaceTests.drawAll(helper, player, new BlockPos(4, 1, 2), List.of(new Stroke(List.of(new Dot(50, 80), new Dot(50, 120)))));
		helper.assertTrue(SurfaceTests.drawings(helper).size() == 1, "The line should join them into one drawing");
		InkworkEntity both = SurfaceTests.drawings(helper).getFirst();
		SurfaceTests.whenWorking(helper, both, () -> {
			stand(helper, player, HERE);
			helper.runAfterDelay(15, () -> player.setShiftKeyDown(true));
			helper.startSequence().thenWaitUntil(() -> helper.assertTrue(isAt(helper, player, beside), "It should lead to the other ring")).thenExecute(() -> {
				helper.assertTrue(both.isRemoved() && !Thresholds.isBurnt(helper.getLevel(), both.getUUID()), "It burnt, and there's nothing left to remember");
				player.discard();
			}).thenSucceed();
		});
	}

	@GameTest
	public void nobodyArrivesUnderAThinFloor(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		stand(helper, player, HERE);
		remember(helper, player, UUID.randomUUID(), new Vec3(6.5, 6, 6.5), new Vec3(0, -1, 0));
		helper.assertTrue(Thresholds.refusal(player, inkwork()) == null, "A ring on a ceiling should lead there");
		helper.setBlock(new BlockPos(6, 5, 6), Blocks.OAK_TRAPDOOR);
		helper.assertTrue(Thresholds.refusal(player, inkwork()) != null, "The trapdoor is in the way");
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 600)
	public void aBlockedWayBurnsNothing(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		draw(helper, player, HERE);
		remember(helper, player, UUID.randomUUID(), new Vec3(6.5, 2, 6.5));
		helper.setBlock(THERE.above(), Blocks.STONE);
		SurfaceTests.whenWorking(helper, SurfaceTests.drawings(helper).getFirst(), () -> {
			stand(helper, player, HERE);
			helper.runAfterDelay(15, () -> player.setShiftKeyDown(true));
			helper.runAfterDelay(75, () -> {
				helper.assertTrue(isAt(helper, player, HERE) && SurfaceTests.drawings(helper).size() == 1, "The player and the ring should stay");
				helper.setBlock(THERE.above(), Blocks.AIR);
				helper.succeedWhen(() -> {
					helper.assertTrue(isAt(helper, player, THERE), "The way should be free again");
					player.discard();
				});
			});
		});
	}

	@GameTest(maxTicks = 600)
	public void ringsWithOtherMarksDontMatch(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		draw(helper, player, HERE, out(Symbol.LANCE));
		draw(helper, player, THERE, in(Symbol.LANCE));
		whenBothWork(helper, () -> {
			stand(helper, player, HERE);
			helper.runAfterDelay(15, () -> player.setShiftKeyDown(true));
			helper.runAfterDelay(75, () -> {
				helper.assertTrue(isAt(helper, player, HERE) && SurfaceTests.drawings(helper).size() == 2, "Nothing should happen");
				player.discard();
				helper.succeed();
			});
		});
	}

	/** Its marks are an address, and it can wait for as long as it takes. */
	@GameTest(maxTicks = 600)
	public void aWaitingRingPushesNothingAndDoesntWear(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		draw(helper, player, HERE, out(Symbol.LOFT));
		InkworkEntity ring = SurfaceTests.drawings(helper).getFirst();
		SurfaceTests.whenWorking(helper, ring, () -> {
			Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(2.5, 2, 2.5));
			helper.runAfterDelay(60, () -> {
				helper.assertTrue(isAt(helper, pig, HERE) && pig.getY() < helper.absoluteVec(new Vec3(0, 2.1, 0)).y, "The pig should stay on the floor");
				helper.assertTrue(SurfaceTests.worn(helper, ring) == 0, "It shouldn't wear, but it's at " + SurfaceTests.worn(helper, ring));
				player.discard();
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 600)
	public void aPageLeadsToItsRing(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		draw(helper, player, THERE);
		SurfaceTests.whenWorking(helper, SurfaceTests.drawings(helper).getFirst(), () -> {
			stand(helper, player, HERE);
			savePage(player);
			helper.succeedWhen(() -> {
				helper.assertTrue(isAt(helper, player, THERE), "The page should take them to the ring");
				helper.assertTrue(SurfaceTests.drawings(helper).isEmpty() && player.getInventory().countItem(InkItems.PAGE) == 0, "The ring and the page should be used up");
				player.discard();
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void aPageThatLeadsNowhereIsKept(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		stand(helper, player, HERE);
		savePage(player);
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(isAt(helper, player, HERE) && player.getInventory().countItem(InkItems.PAGE) == 1, "The page should be kept");
			player.discard();
			helper.succeed();
		});
	}

	/** The world remembers a ring whose drawing isn't loaded, and burns it once it is. */
	@GameTest
	public void aRingWorksWhileItIsntLoaded(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		stand(helper, player, HERE);
		UUID drawing = UUID.randomUUID();
		remember(helper, player, drawing, new Vec3(6.5, 2, 6.5));
		Thresholds.follow(player, inkwork());
		helper.assertTrue(isAt(helper, player, THERE), "It should lead there");
		helper.assertTrue(Thresholds.refusal(player, inkwork()) != null, "It should only work once");
		helper.assertTrue(Thresholds.isBurnt(helper.getLevel(), drawing) && !Thresholds.isBurnt(helper.getLevel(), drawing), "The drawing should burn once, when it's loaded");
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 600)
	public void aRingThatIsRubbedOutLeadsNowhere(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		draw(helper, player, THERE);
		InkworkEntity ring = SurfaceTests.drawings(helper).getFirst();
		SurfaceTests.whenWorking(helper, ring, () -> {
			helper.assertTrue(Thresholds.refusal(player, inkwork()) == null, "It should be known");
			ring.discard();
			helper.assertTrue(Thresholds.refusal(player, inkwork()) != null, "It should be forgotten");
			player.discard();
			helper.succeed();
		});
	}

	@GameTest
	public void nobodyArrivesInAWallOrInLava(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		stand(helper, player, HERE);
		remember(helper, player, UUID.randomUUID(), new Vec3(6.5, 2, 6.5));
		for (var block : List.of(Blocks.STONE, Blocks.LAVA)) {
			helper.setBlock(THERE.above(), block);
			Thresholds.follow(player, inkwork());
			helper.assertTrue(isAt(helper, player, HERE) && Thresholds.refusal(player, inkwork()) != null, "They should stay out of " + block);
		}
		helper.setBlock(THERE.above(), Blocks.AIR);
		helper.assertTrue(Thresholds.refusal(player, inkwork()) == null, "The ring should still be there");
		Thresholds.follow(player, inkwork());
		helper.assertTrue(isAt(helper, player, THERE), "And lead there again");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void aRingOverLavaLeadsNowhere(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		stand(helper, player, HERE);
		remember(helper, player, UUID.randomUUID(), new Vec3(6.5, 7.5, 6), new Vec3(0, 0, 1));
		helper.assertTrue(Thresholds.refusal(player, inkwork()) == null, "It should lead there while there's a floor");
		helper.setBlock(THERE.above(), Blocks.LAVA);
		helper.assertTrue(Thresholds.refusal(player, inkwork()) != null, "They would fall into the lava");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void nobodyArrivesUnderTheFloorOfACoveredRing(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		stand(helper, player, HERE);
		helper.setBlock(new BlockPos(6, 5, 6), Blocks.STONE);
		helper.setBlock(new BlockPos(6, 6, 6), Blocks.STONE);
		remember(helper, player, UUID.randomUUID(), new Vec3(6.5, 6, 6.5));
		helper.assertTrue(Thresholds.refusal(player, inkwork()) != null, "There's only space under the floor");
		player.discard();
		helper.succeed();
	}

	/** Whatever the spell reaches with its marks. */
	@GameTest(maxTicks = 600)
	public void onlyWhatIsInTheRingGoes(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		List<Stroke> mix = new ArrayList<>(Drawings.ring(0));
		mix.addAll(Drawings.symbol(Symbol.THRESHOLD, -0.27, 0, 0.42, 0));
		mix.addAll(Drawings.symbol(Symbol.GLOW, 0.27, 0, 0.42, 0));
		mix.addAll(Drawings.symbol(Symbol.BLOOM, 0, -0.68, 0.3, 0));
		SurfaceTests.drawAll(helper, player, HERE, mix);
		SurfaceTests.drawAll(helper, player, THERE, mix);
		whenBothWork(helper, () -> {
			player.snapTo(helper.absoluteVec(new Vec3(4.1, 2, 2.5)));
			helper.runAfterDelay(15, () -> player.setShiftKeyDown(true));
			helper.runAfterDelay(60, () -> {
				helper.assertTrue(player.position().distanceTo(helper.absoluteVec(new Vec3(4.1, 2, 2.5))) < 0.5, "They crouched beside the ring");
				player.setShiftKeyDown(false);
				stand(helper, player, HERE);
			});
			helper.runAfterDelay(80, () -> {
				player.setShiftKeyDown(true);
			});
			helper.startSequence().thenIdle(80).thenWaitUntil(() -> helper.assertTrue(isAt(helper, player, THERE), "The player should be at the other ring")).thenExecute(player::discard).thenSucceed();
		});
	}

	@GameTest
	public void theSizeOfMarksDoesntChangeTheAddress(GameTestHelper helper) {
		Set<String> addresses = new HashSet<>();
		for (double size : new double[] {0.28, 0.3, 0.32}) {
			List<Stroke> strokes = new ArrayList<>(Drawings.spell(Symbol.THRESHOLD));
			strokes.addAll(Drawings.symbol(Symbol.LANCE, 0, -0.68, size, 0));
			strokes.addAll(Drawings.symbol(Symbol.LANCE, 0, 0.68, 0.6 - size, 0));
			addresses.add(address(InkworkReader.read(strokes).getFirst()));
		}
		helper.assertTrue(addresses.size() == 1, "They look the same: " + addresses);
		addresses.add(address(inkwork(out(Symbol.LANCE))));
		addresses.add(address(inkwork(in(Symbol.LANCE))));
		addresses.add(address(inkwork()));
		helper.assertTrue(addresses.size() == 4, "These don't: " + addresses);
		helper.succeed();
	}

	@GameTest
	public void aRingIsSavedWhole(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		Thresholds.Ring ring = ring(player, UUID.randomUUID(), new Vec3(0.1, -63.7, 1e6 / 3), UP);
		var saved = Thresholds.Ring.CODEC.encodeStart(JsonOps.INSTANCE, ring).getOrThrow();
		helper.assertTrue(Thresholds.Ring.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow().equals(ring), "It should come back as it was");
		player.discard();
		helper.succeed();
	}

	private static ServerPlayer scribe(GameTestHelper helper) {
		ServerPlayer player = SurfaceTests.floor(helper);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
		return player;
	}

	private static Entity item(GameTestHelper helper, Item what, Vec3 at) {
		Entity item = helper.spawnItem(what, at);
		item.setDeltaMovement(Vec3.ZERO);
		return item;
	}

	private static String address(Inkwork inkwork) {
		return Thresholds.ring(UUID.randomUUID(), UUID.randomUUID(), inkwork, Vec3.ZERO, UP).address();
	}

	private static void draw(GameTestHelper helper, ServerPlayer player, BlockPos middle, Drawings.Mark... marks) {
		SurfaceTests.drawAll(helper, player, middle, Drawings.spell(Symbol.THRESHOLD, marks));
	}

	private static void savePage(ServerPlayer player) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(InkItems.PAGE));
		player.setItemInHand(InteractionHand.OFF_HAND, SurfaceTests.pen());
		Pages.save(player, PageTests.page(Drawings.spell(Symbol.THRESHOLD)));
	}

	private static void whenBothWork(GameTestHelper helper, Runnable then) {
		helper.assertTrue(SurfaceTests.drawings(helper).size() == 2, "There should be two drawings");
		helper.startSequence().thenWaitUntil(() -> helper.assertTrue(SurfaceTests.drawings(helper).stream().allMatch(SurfaceTests::isWorking), "Both should work")).thenExecute(then);
	}

	private static Inkwork inkwork(Drawings.Mark... marks) {
		return InkworkReader.read(Drawings.spell(Symbol.THRESHOLD, marks)).getFirst();
	}

	private static Thresholds.Ring ring(ServerPlayer player, UUID drawing, Vec3 at, Vec3 out) {
		return new Thresholds.Ring(drawing, player.getUUID(), address(inkwork()), at, out, 1);
	}

	private static void remember(GameTestHelper helper, ServerPlayer player, UUID drawing, Vec3 at) {
		remember(helper, player, drawing, at, UP);
	}

	private static void remember(GameTestHelper helper, ServerPlayer player, UUID drawing, Vec3 at, Vec3 out) {
		Thresholds.open(helper.getLevel(), drawing, List.of(ring(player, drawing, helper.absoluteVec(at), out)));
	}

	private static void stand(GameTestHelper helper, ServerPlayer player, BlockPos ring) {
		player.snapTo(helper.absoluteVec(Vec3.atBottomCenterOf(ring.above())));
	}

	private static boolean isAt(GameTestHelper helper, Entity entity, BlockPos ring) {
		return entity.position().distanceTo(helper.absoluteVec(Vec3.atBottomCenterOf(ring.above()))) < 1;
	}
}
