package com.superawesomestuff.inkmagic.gametest;

import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.out;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.Rules;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.surface.InkworkEntity;
import com.superawesomestuff.inkmagic.surface.Surface;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Drawing on the sides of blocks. */
public class SurfaceTests {
	@GameTest
	public void dotsKeepTheirPlaceOnEveryFace(GameTestHelper helper) {
		BlockPos block = new BlockPos(-3, 70, 12);
		for (Direction face : Direction.values()) {
			Surface surface = new Surface(block, face);
			Dot dot = new Dot(0.25F, 0.75F);
			Vec3 point = surface.toWorld(dot);
			helper.assertTrue(surface.toDot(point).distanceTo(dot) < 1e-4, face + ": " + dot + " became " + surface.toDot(point));
			helper.assertTrue(surface.under(dot).equals(block), face + ": the ink should be on the block");
			helper.assertTrue(Math.abs(point.subtract(Vec3.atCenterOf(block)).dot(surface.out()) - 0.5) < 1e-6, face + ": the ink should be on the side");
			// For a reader, right and down make a turn that points into the surface. The other way round is a mirror image.
			helper.assertTrue(surface.right().cross(surface.down()).distanceTo(surface.out().scale(-1)) < 1e-6, face + ": the drawing is mirrored");
		}
		helper.succeed();
	}

	@GameTest
	public void aDrawingCanCrossBlocksButNotSteps(GameTestHelper helper) {
		Surface surface = new Surface(new BlockPos(0, 64, 0), Direction.UP);
		helper.assertTrue(surface.under(new Dot(1.5F, 0.5F)).equals(new BlockPos(1, 64, 0)), "Right on a floor is east");
		helper.assertTrue(new Surface(new BlockPos(0, 64, 0), Direction.SOUTH).under(new Dot(1.5F, 1.5F)).equals(new BlockPos(1, 63, 0)), "Right on a wall facing south is east, and down is down");
		helper.assertTrue(surface.isLevelWith(new Surface(new BlockPos(5, 64, -3), Direction.UP)), "The same floor");
		helper.assertTrue(!surface.isLevelWith(new Surface(new BlockPos(1, 65, 0), Direction.UP)), "A step up is another surface");
		helper.assertTrue(!surface.isLevelWith(new Surface(new BlockPos(0, 64, 0), Direction.DOWN)), "The ceiling below is another surface");
		helper.succeed();
	}

	@GameTest(maxTicks = 600)
	public void aClosedRingWorksUntilItsBroken(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.spell(Symbol.GALE, out(Symbol.LOFT)));
		InkworkEntity inkwork = only(helper);
		whenWorking(helper, inkwork, () -> {
			Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
			helper.runAfterDelay(15, () -> {
				helper.assertTrue(pig.getY() > helper.absoluteVec(new Vec3(0, 2.2, 0)).y, "The pig should be lifted off the floor, not at " + pig.getY());
				Surfaces.rub(player, inkwork.surface(), new Stroke(List.of(inkwork.strokes().getFirst().dots().getFirst())));
				helper.runAfterDelay(20, () -> {
					helper.assertTrue(!isWorking(inkwork) && inkwork.isAlive(), "A broken ring should stop but keep its ink");
					player.discard();
					helper.succeed();
				});
			});
		});
	}

	@GameTest(maxTicks = 600)
	public void aDrawingAtWorkFarAwayPassesATrial(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.spell(Symbol.GLOW));
		whenWorking(helper, only(helper), () -> {
			helper.assertFalse(CopybookTests.passed(player, "standing_order"), "They're still beside it");
			player.snapTo(player.position().add(0, 70, 0));
			helper.succeedWhen(() -> {
				helper.assertTrue(CopybookTests.passed(player, "standing_order"), "It works while they're 70 blocks away");
				player.discard();
			});
		});
	}

	@GameTest(maxTicks = 600, environment = "inkmagic:one_drawing")
	public void onlySoManyDrawingsWorkForOnePlayer(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
		drawAll(helper, player, new BlockPos(2, 1, 2), Drawings.spell(Symbol.GLOW));
		InkworkEntity first = only(helper);
		whenWorking(helper, first, () -> {
			drawAll(helper, player, new BlockPos(6, 1, 6), Drawings.spell(Symbol.GLOW));
			InkworkEntity second = drawings(helper).stream().filter(drawing -> drawing != first).findFirst().orElseThrow();
			helper.runAfterDelay(60, () -> {
				helper.assertTrue(isWorking(first) && !isWorking(second), "The second one should wait its turn");
				GameRules rules = helper.getLevel().getGameRules();
				rules.set(Rules.WORKING_DRAWINGS, 2, helper.getLevel().getServer());
				whenWorking(helper, second, () -> {
					rules.set(Rules.WORKING_DRAWINGS, 1, helper.getLevel().getServer());
					helper.runAfterDelay(5, () -> {
						helper.assertTrue(isWorking(first) && !isWorking(second), "With less room, the one that started first should go on");
						// Another player adds a line, which makes the first drawing theirs.
						ServerPlayer friend = helper.makeMockServerPlayerInLevel();
						friend.snapTo(player.position(), player.getYRot(), player.getXRot());
						friend.setItemInHand(InteractionHand.MAIN_HAND, player.getMainHandItem().copy());
						Surfaces.draw(friend, first.surface(), new Stroke(List.of(new Dot(1.4F, 1.4F), new Dot(1.6F, 1.4F))), false);
						helper.assertTrue(drawings(helper).size() == 2, "The line should join the first drawing");
						whenWorking(helper, second, () -> {
							player.discard();
							friend.discard();
							helper.succeed();
						});
					});
				});
			});
		});
	}

	@GameTest(maxTicks = 600)
	public void inkGoesWithTheBlockUnderIt(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.spell(Symbol.GLOW));
		InkworkEntity inkwork = only(helper);
		int before = dots(inkwork);
		helper.setBlock(new BlockPos(4, 1, 3), Blocks.AIR);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(inkwork.isAlive() && dots(inkwork) < before && !isWorking(inkwork), "Losing a block should break the ring");
			for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 7, 1, 7)) {
				helper.setBlock(pos, Blocks.AIR);
			}
			helper.runAfterDelay(30, () -> {
				helper.assertTrue(inkwork.isRemoved(), "Without blocks there's no ink");
				player.discard();
				helper.succeed();
			});
		});
	}

	@GameTest
	public void linesOutOfReachOrWithoutInkAreRefused(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		Surface surface = new Surface(helper.absolutePos(new BlockPos(4, 1, 4)), Direction.UP);
		Surfaces.draw(player, new Surface(surface.origin().east(20), Direction.UP), LINE, false);
		Surfaces.draw(player, new Surface(surface.origin(), Direction.DOWN), LINE, false);
		player.getMainHandItem().set(InkItems.INK, 0F);
		Surfaces.draw(player, surface, LINE, false);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		Surfaces.draw(player, surface, LINE, false);
		helper.assertTrue(drawings(helper).isEmpty(), "Nothing should be drawn");
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 600)
	public void powerUnderTheGapClosesTheRing(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		List<Stroke> open = new ArrayList<>(Drawings.spell(Symbol.GLOW));
		open.set(0, Drawings.ring(0.6).getFirst());
		drawAll(helper, player, open);
		helper.runAfterDelay(20, () -> {
			InkworkEntity inkwork = only(helper);
			helper.assertTrue(!isWorking(inkwork), "An open ring should wait");
			// The gap is on the right, just before the start of the ring.
			helper.setBlock(new BlockPos(5, 0, 4), Blocks.REDSTONE_BLOCK);
			whenWorking(helper, inkwork, () -> {
				helper.setBlock(new BlockPos(5, 0, 4), Blocks.AIR);
				helper.runAfterDelay(3, () -> {
					helper.assertTrue(!isWorking(inkwork), "Without power it should stop");
					player.discard();
					helper.succeed();
				});
			});
		});
	}

	@GameTest(maxTicks = 600)
	public void waterWashesInkAwayUnlessItsWaxed(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.spell(Symbol.GLOW));
		InkworkEntity inkwork = only(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HONEYCOMB, 2));
		BlockPos middle = helper.absolutePos(new BlockPos(4, 1, 4));
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(middle).add(0, 0.5, 0), Direction.UP, middle, false);
		for (int i = 0; i < 2; i++) {
			player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
		}
		helper.assertTrue(inkwork.isWaxed() && player.getMainHandItem().getCount() == 1, "One honeycomb should wax it once, leaving " + player.getMainHandItem());
		int before = dots(inkwork);
		helper.setBlock(new BlockPos(4, 2, 4), Blocks.WATER);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(dots(inkwork) == before, "Waxed ink should stay under water");
			inkwork.discard();
			for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 7, 2, 7)) {
				helper.setBlock(pos, Blocks.AIR);
			}
			player.setItemInHand(InteractionHand.MAIN_HAND, pen());
			Surfaces.draw(player, at(helper, 4, 4), LINE, false);
			InkworkEntity plain = only(helper);
			helper.setBlock(new BlockPos(4, 2, 4), Blocks.WATER);
			helper.runAfterDelay(25, () -> {
				helper.assertTrue(plain.isRemoved(), "Water should wash plain ink away");
				player.discard();
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 600)
	public void aLineBetweenDrawingsJoinsThem(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		Surface left = at(helper, 2, 4), right = at(helper, 6, 4);
		Surfaces.draw(player, left, LINE, false);
		Surfaces.draw(player, right, LINE, false);
		helper.assertTrue(drawings(helper).size() == 2, "Lines far apart are drawings of their own");
		Surfaces.draw(player, left, new Stroke(List.of(new Dot(1, 0.5F), new Dot(4, 0.5F))), false);
		helper.assertTrue(only(helper).strokes().size() == 3, "The line should join them");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void drawingUsesInk(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		Surfaces.draw(player, at(helper, 4, 4), new Stroke(List.of(new Dot(0, 0.5F), new Dot(2, 0.5F))), false);
		float left = player.getMainHandItem().get(InkItems.INK);
		helper.assertTrue(Math.abs(InkItems.FULL_PEN - 1 - left) < 0.02, "Two blocks of line should use 1 page width of ink, leaving " + left);
		player.discard();
		helper.succeed();
	}

	/** Ink wears out only while it works, survives a save, and a little fresh ink doesn't renew all of it. */
	@GameTest(maxTicks = 600)
	public void wornInkStaysWornAndRunsOut(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.spell(Symbol.GLOW));
		InkworkEntity first = only(helper);
		CompoundTag saved = save(helper, first);
		helper.assertTrue(saved.getFloatOr("worn", -1) == 0, "New ink should be fresh");
		first.discard();
		saved.putFloat("worn", 0.5F);
		InkworkEntity loaded = load(helper, saved);
		helper.assertTrue(loaded.strokes().equals(load(helper, save(helper, loaded)).strokes()) && loaded.surface().equals(first.surface()), "A drawing should survive a save");
		drawings(helper).stream().filter(inkwork -> inkwork != loaded).forEach(InkworkEntity::discard);
		Surfaces.draw(player, at(helper, 4, 4), LINE, false);
		helper.assertTrue(loaded.faded() > 0.4F && loaded.faded() < 0.5F, "A short line should renew only a little: " + loaded.faded());
		loaded.discard();
		saved.putFloat("worn", 0.9999F);
		InkworkEntity last = load(helper, saved);
		helper.succeedWhen(() -> {
			helper.assertTrue(last.isRemoved(), "Worn ink should be gone");
			player.discard();
		});
	}

	@GameTest(maxTicks = 600)
	public void anEmptyRingTakesOnlyItsOwnInk(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		Surfaces.draw(player, at(helper, 4, 4), new Stroke(List.of(new Dot(-1.8F, 0.5F), new Dot(-1, 0.5F))), false);
		drawAll(helper, player, Drawings.ring(0));
		InkworkEntity inkwork = only(helper);
		helper.succeedWhen(() -> {
			helper.assertTrue(inkwork.isAlive() && inkwork.strokes().size() == 1, "Only the line outside should be left, not " + inkwork.strokes().size() + " strokes");
			player.discard();
		});
	}

	/** Pets and villagers mustn't die to a spell that nobody answers for. */
	@GameTest(maxTicks = 600)
	public void withoutItsScribeASpellHarmsNothing(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.spell(Symbol.RIME));
		CompoundTag saved = save(helper, only(helper));
		only(helper).discard();
		saved.store("scribe", UUIDUtil.CODEC, UUID.randomUUID());
		InkworkEntity inkwork = load(helper, saved);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		whenWorking(helper, inkwork, () -> helper.runAfterDelay(200, () -> {
			helper.assertTrue(isWorking(inkwork), "It should still work");
			helper.assertTrue(pig.getHealth() == pig.getMaxHealth() && pig.getTicksFrozen() == 0, "The pig should be fine, not at " + pig.getHealth());
			player.discard();
			helper.succeed();
		}));
	}

	@GameTest(maxTicks = 600)
	public void claimsKeepOthersPensOut(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.spell(Symbol.GLOW));
		InkworkEntity inkwork = only(helper);
		int before = dots(inkwork);
		for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 7, 1, 7)) {
			SpellTests.CLAIMED.add(helper.absolutePos(pos).immutable());
		}
		Surfaces.rub(player, inkwork.surface(), new Stroke(List.of(inkwork.strokes().getFirst().dots().getFirst())));
		Surfaces.draw(player, at(helper, 4, 4), LINE, false);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HONEYCOMB));
		BlockPos middle = helper.absolutePos(new BlockPos(4, 1, 4));
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(middle).add(0, 0.5, 0), Direction.UP, middle, false));
		SpellTests.CLAIMED.removeIf(pos -> helper.getBounds().contains(Vec3.atCenterOf(pos)));
		helper.assertTrue(dots(inkwork) == before && !inkwork.isWaxed(), "Nothing should change in a claim");
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 600)
	public void pulsingARingDoesntSaveInk(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		List<Stroke> open = new ArrayList<>(Drawings.spell(Symbol.GLOW));
		open.set(0, Drawings.ring(0.6).getFirst());
		drawAll(helper, player, open);
		InkworkEntity inkwork = only(helper);
		BlockPos power = new BlockPos(5, 0, 4);
		helper.setBlock(power, Blocks.REDSTONE_BLOCK);
		whenWorking(helper, inkwork, () -> {
			float before = worn(helper, inkwork);
			for (int i = 0; i < 100; i++) {
				boolean on = i % 2 == 0;
				helper.runAfterDelay(1 + i, () -> helper.setBlock(power, on ? Blocks.AIR : Blocks.REDSTONE_BLOCK));
			}
			helper.runAfterDelay(101, () -> {
				// 100 ticks are about 10 castings, and each wears 10 ticks of a spell that lasts 10 minutes at most.
				float castings = (worn(helper, inkwork) - before) * 20 * 600 / 10;
				helper.assertTrue(castings >= 8 && castings < 20, "Pulsing should wear as much as staying on, not " + castings + " castings");
				player.discard();
				helper.succeed();
			});
		});
	}

	@GameTest
	public void freshInkDoesntRenewWornInk(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.spell(Symbol.GLOW));
		CompoundTag saved = save(helper, only(helper));
		saved.putFloat("worn", 0.9F);
		for (boolean wornFirst : new boolean[] {true, false}) {
			drawings(helper).forEach(InkworkEntity::discard);
			Surface side = at(helper, 6, 4);
			Stroke dash = new Stroke(List.of(new Dot(0.7F, 0.5F), new Dot(0.8F, 0.5F)));
			if (wornFirst) {
				load(helper, saved.copy());
			}
			Surfaces.draw(player, side, dash, false);
			if (!wornFirst) {
				load(helper, saved.copy());
			}
			helper.assertTrue(drawings(helper).size() == 2, "The dash should be apart, not among " + drawings(helper).size());
			Surfaces.draw(player, side, new Stroke(List.of(new Dot(-0.4F, 0.5F), new Dot(0.7F, 0.5F))), false);
			helper.assertTrue(only(helper).faded() > 0.6F, "A little fresh ink should renew only a little, not down to " + only(helper).faded());
		}
		player.discard();
		helper.succeed();
	}

	/** The client sends a slow line in pieces, and those of a wide ring are never near its heart. */
	@GameTest(maxTicks = 600)
	public void aWideRingDrawnSlowlyKeepsItsHeart(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
		Surface surface = at(helper, 4, 4);
		List<Stroke> strokes = Drawings.symbol(Symbol.GLOW, 0, 0, 0.5, 0);
		for (Stroke stroke : strokes) {
			Surfaces.draw(player, surface, scaled(stroke, 2.8F), false);
		}
		for (int i = 0; i < 16; i++) {
			Surfaces.draw(player, surface, scaled(Drawings.arc(Math.TAU * i / 16, Math.TAU * (i + 1) / 16), 2.8F), i > 0);
		}
		InkworkEntity inkwork = only(helper);
		helper.assertTrue(inkwork.strokes().size() == strokes.size() + 1, "The ring should be one stroke, not part of " + inkwork.strokes().size());
		whenWorking(helper, inkwork, () -> {
			player.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 600)
	public void aRingAroundAScribbleKeepsItsInk(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		List<Stroke> strokes = new ArrayList<>(List.of(new Stroke(List.of(new Dot(80, 100), new Dot(120, 101)))));
		strokes.addAll(Drawings.ring(0));
		drawAll(helper, player, strokes);
		InkworkEntity inkwork = only(helper);
		helper.runAfterDelay(200, () -> {
			helper.assertTrue(inkwork.isAlive() && inkwork.strokes().size() == 2 && !isWorking(inkwork), "A heart that can't be read should wait to be mended");
			player.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 600)
	public void aDrawingDoesntHoldDownPlates(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.ring(0.6));
		BlockPos plate = new BlockPos(4, 2, 4);
		helper.setBlock(plate, Blocks.OAK_PRESSURE_PLATE);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2.1, 4.5));
		helper.runAfterDelay(20, () -> {
			helper.assertBlockProperty(plate, BlockStateProperties.POWERED, true);
			pig.discard();
			helper.runAfterDelay(50, () -> {
				helper.assertBlockProperty(plate, BlockStateProperties.POWERED, false);
				player.discard();
				helper.succeed();
			});
		});
	}

	@GameTest
	public void aLineInPiecesIsOneStroke(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		Surface surface = at(helper, 4, 4);
		Surfaces.draw(player, surface, LINE, false);
		Surfaces.draw(player, surface, new Stroke(List.of(LINE.dots().getLast(), new Dot(0.8F, 0.9F))), true);
		helper.assertTrue(only(helper).strokes().size() == 1, "The second piece should carry on the first");
		Surfaces.draw(player, surface, new Stroke(List.of(new Dot(0.8F, 0.9F), new Dot(0.2F, 0.9F))), false);
		helper.assertTrue(only(helper).strokes().size() == 2, "A new line should be a stroke of its own");
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 600)
	public void aLatticeLeavesItsOwnDrawingOpen(GameTestHelper helper) {
		ServerPlayer player = floor(helper);
		drawAll(helper, player, Drawings.spell(Symbol.RIME, out(Symbol.LATTICE)));
		InkworkEntity inkwork = only(helper);
		whenWorking(helper, inkwork, () -> helper.runAfterDelay(50, () -> {
			helper.assertTrue(isWorking(inkwork), "The lattice shouldn't cover its own ink");
			helper.assertBlockPresent(Blocks.PACKED_ICE, new BlockPos(4, 3, 4));
			player.discard();
			helper.succeed();
		}));
	}

	private static Surface at(GameTestHelper helper, int x, int z) {
		return new Surface(helper.absolutePos(new BlockPos(x, 1, z)), Direction.UP);
	}

	private static CompoundTag save(GameTestHelper helper, InkworkEntity inkwork) {
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
		inkwork.saveWithoutId(out);
		CompoundTag tag = out.buildResult();
		tag.remove("UUID");
		return tag;
	}

	private static InkworkEntity load(GameTestHelper helper, CompoundTag tag) {
		InkworkEntity inkwork = new InkworkEntity(Surfaces.INKWORK, helper.getLevel());
		inkwork.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
		helper.getLevel().addFreshEntity(inkwork);
		return inkwork;
	}

	private static final Stroke LINE = new Stroke(List.of(new Dot(0.2F, 0.5F), new Dot(0.8F, 0.5F)));

	/** A stone floor with a player in the middle who holds a full pen. */
	private static ServerPlayer floor(GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 7, 1, 7)) {
			helper.setBlock(pos, Blocks.STONE);
		}
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.snapTo(helper.absoluteVec(new Vec3(6.5, 2, 6.5)));
		player.setItemInHand(InteractionHand.MAIN_HAND, pen());
		return player;
	}

	private static ItemStack pen() {
		ItemStack pen = new ItemStack(InkItems.PEN);
		pen.set(InkItems.INK, InkItems.FULL_PEN);
		return pen;
	}

	/** Shrinks a test drawing, which is 200 wide, to a ring with a radius of 1 around the middle of the floor. */
	private static void drawAll(GameTestHelper helper, ServerPlayer player, List<Stroke> strokes) {
		drawAll(helper, player, new BlockPos(4, 1, 4), strokes);
	}

	private static void drawAll(GameTestHelper helper, ServerPlayer player, BlockPos middle, List<Stroke> strokes) {
		Surface surface = new Surface(helper.absolutePos(middle), Direction.UP);
		for (Stroke stroke : strokes) {
			Surfaces.draw(player, surface, scaled(stroke, 1), false);
		}
	}

	private static Stroke scaled(Stroke stroke, float radius) {
		return new Stroke(stroke.dots().stream().map(dot -> new Dot((dot.x() / 100 - 1) * radius + 0.5F, (dot.y() / 100 - 1) * radius + 0.5F)).toList());
	}

	private static List<InkworkEntity> drawings(GameTestHelper helper) {
		return helper.getLevel().getEntitiesOfClass(InkworkEntity.class, helper.getBounds());
	}

	private static InkworkEntity only(GameTestHelper helper) {
		helper.assertTrue(drawings(helper).size() == 1, "There should be one drawing, not " + drawings(helper).size());
		return drawings(helper).getFirst();
	}

	/** Drawings are read off the server thread, and tests run faster than real time, so how many ticks that takes varies. */
	private static void whenWorking(GameTestHelper helper, InkworkEntity inkwork, Runnable then) {
		helper.startSequence().thenWaitUntil(() -> helper.assertTrue(isWorking(inkwork), "The spell should work")).thenExecute(then);
	}

	private static float worn(GameTestHelper helper, InkworkEntity inkwork) {
		return save(helper, inkwork).getFloatOr("worn", -1);
	}

	private static boolean isWorking(InkworkEntity inkwork) {
		return inkwork.glow() != 0;
	}

	private static int dots(InkworkEntity inkwork) {
		return inkwork.strokes().stream().mapToInt(stroke -> stroke.dots().size()).sum();
	}
}
