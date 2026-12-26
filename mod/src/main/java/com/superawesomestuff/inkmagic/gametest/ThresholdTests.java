package com.superawesomestuff.inkmagic.gametest;

import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.in;
import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.out;

import com.mojang.serialization.JsonOps;
import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import com.superawesomestuff.inkmagic.surface.InkworkEntity;
import com.superawesomestuff.inkmagic.threshold.Thresholds;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Rings that become one place. */
public class ThresholdTests {
	/** Of two rings on the floor that {@link SurfaceTests#floor} builds, whose radius is 1. */
	private static final BlockPos HERE = new BlockPos(2, 1, 2), THERE = new BlockPos(6, 1, 6);

	@GameTest(maxTicks = 600)
	public void crouchingInARingLeadsToItsMatchAndBurnsBoth(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		draw(helper, player, HERE, out(Symbol.LANCE));
		draw(helper, player, THERE, out(Symbol.LANCE), out(Symbol.LANCE));
		whenBothWork(helper, () -> {
			stand(helper, player, HERE);
			Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(2.9, 2, 2.5));
			Entity stand = helper.spawn(EntityTypes.ARMOR_STAND, new Vec3(2.1, 2, 2.5));
			helper.runAfterDelay(15, () -> {
				helper.assertTrue(isAt(helper, player, HERE), "Standing in it isn't enough");
				player.setShiftKeyDown(true);
			});
			helper.startSequence().thenIdle(30).thenExecute(() -> helper.assertTrue(isAt(helper, player, HERE), "Crouching for a moment isn't enough")).thenWaitUntil(() -> helper.assertTrue(isAt(helper, player, THERE), "The player should be at the other ring")).thenExecute(() -> {
				helper.assertTrue(isAt(helper, pig, THERE), "The pig should come along");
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
		Casting.cast(spell(), Origin.inHand(player));
		helper.assertTrue(isAt(helper, player, THERE), "It should lead there");
		helper.assertTrue(Thresholds.refusal(player, spell()) != null, "It should only work once");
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
			helper.assertTrue(Thresholds.refusal(player, spell()) == null, "It should be known");
			ring.discard();
			helper.assertTrue(Thresholds.refusal(player, spell()) != null, "It should be forgotten");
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
			Casting.cast(spell(), Origin.inHand(player));
			helper.assertTrue(isAt(helper, player, HERE) && Thresholds.refusal(player, spell()) != null, "They should stay out of " + block);
		}
		helper.setBlock(THERE.above(), Blocks.AIR);
		helper.assertTrue(Thresholds.refusal(player, spell()) == null, "The ring should still be there");
		Casting.cast(spell(), Origin.inHand(player));
		helper.assertTrue(isAt(helper, player, THERE), "And lead there again");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void aRingIsSavedWhole(GameTestHelper helper) {
		ServerPlayer player = scribe(helper);
		Thresholds.Ring ring = ring(player, UUID.randomUUID(), new Vec3(0.1, -63.7, 1e6 / 3));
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

	private static Spell spell() {
		return new Spell(List.of(Symbol.THRESHOLD), Map.of(), 1, 1, 60, 0, 0);
	}

	private static Thresholds.Ring ring(ServerPlayer player, UUID drawing, Vec3 at) {
		return Thresholds.ring(drawing, player.getUUID(), spell(), new Origin(player.level(), player, at, new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), false));
	}

	private static void remember(GameTestHelper helper, ServerPlayer player, UUID drawing, Vec3 at) {
		Thresholds.open(helper.getLevel(), drawing, List.of(ring(player, drawing, helper.absoluteVec(at))));
	}

	private static void stand(GameTestHelper helper, ServerPlayer player, BlockPos ring) {
		player.snapTo(helper.absoluteVec(Vec3.atBottomCenterOf(ring.above())));
	}

	private static boolean isAt(GameTestHelper helper, Entity entity, BlockPos ring) {
		return entity.position().distanceTo(helper.absoluteVec(Vec3.atBottomCenterOf(ring.above()))) < 1;
	}
}
