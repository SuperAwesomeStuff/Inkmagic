package com.superawesomestuff.inkmagic.gametest;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.echo.EchoBlock;
import com.superawesomestuff.inkmagic.echo.EchoEntity;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import com.superawesomestuff.inkmagic.surface.Surface;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Yore, and the echoes of blocks that it brings back. */
public class EchoTests {
	/** Within reach of a page held by the player that {@link #player} makes. */
	private static final BlockPos HERE = new BlockPos(4, 2, 4), ABOVE = HERE.above();

	@GameTest
	public void lostBlocksComeBackAsEchoesForHunger(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lose(helper, HERE, Blocks.STONE);
		helper.setBlock(ABOVE, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
		helper.setBlock(ABOVE, Blocks.AIR);
		float before = fed(player);
		cast(player, 60);
		EchoEntity stone = echo(helper, HERE), slab = echo(helper, ABOVE);
		helper.assertTrue(stone.past().is(Blocks.STONE) && slab.past().is(Blocks.STONE_SLAB), "The echoes should be of what was there");
		double foot = slab.getBlockState().getCollisionShape(helper.getLevel(), slab.getBlockPos()).min(Direction.Axis.Y);
		helper.assertTrue(foot == 0.5, "The echo of an upper slab should have its shape, not start at " + foot);
		// The game turns at most 4 exhaustion into a point of hunger each tick.
		for (int i = 0; i < 6; i++) {
			cast(player, 60);
			player.getFoodData().tick(player);
		}
		helper.assertTrue(fed(player) == before, "Echoes that are already there cost nothing");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void manyEchoesMakeTheirCasterHungryAndThenStop(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getFoodData().setFoodLevel(1);
		player.getFoodData().setSaturation(0);
		for (BlockPos pos : BlockPos.betweenClosed(3, 1, 3, 5, 3, 5)) {
			lose(helper, pos, Blocks.STONE);
		}
		Casting.cast(new Spell(List.of(Symbol.YORE), Map.of(), 2, 1, 60, 0, 0), Origin.inHand(player));
		long echoes = echoes(helper);
		helper.assertTrue(echoes == 5, "One point of food should be enough for 5 echoes, not " + echoes);
		for (int i = 0; i < 3; i++) {
			player.getFoodData().tick(player);
		}
		player.getFoodData().setFoodLevel(0);
		BlockPos.betweenClosed(3, 1, 3, 5, 3, 5).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
		cast(player, 60);
		helper.assertBlockPresent(Blocks.AIR, HERE);
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void echoesOnlyFillWhatIsEmpty(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lose(helper, HERE, Blocks.STONE);
		lose(helper, ABOVE, Blocks.STONE);
		helper.setBlock(HERE, Blocks.WATER);
		helper.setBlock(ABOVE, Blocks.DIRT);
		cast(player, 60);
		helper.assertBlockPresent(Blocks.WATER, HERE);
		helper.assertBlockPresent(Blocks.DIRT, ABOVE);
		helper.setBlock(HERE, Blocks.AIR);
		helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		cast(player, 60);
		helper.assertBlockPresent(Blocks.AIR, HERE);
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void whatHeldThingsIsntRemembered(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lose(helper, HERE, Blocks.CHEST);
		cast(player, 60);
		helper.assertBlockPresent(Blocks.AIR, HERE);
		player.discard();
		helper.succeed();
	}

	/** The ink of this spell works for 8 seconds, so its echoes last 4. */
	@GameTest(maxTicks = 200)
	public void echoesWearOffUnlessTheyreRenewed(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lose(helper, HERE, Blocks.STONE);
		cast(player, 8);
		helper.runAfterDelay(10, () -> helper.assertFalse(helper.getBlockState(HERE).getValue(EchoBlock.FADING), "It should be steady at first"));
		helper.runAfterDelay(50, () -> {
			helper.assertTrue(helper.getBlockState(HERE).getValue(EchoBlock.FADING), "It should show that it's about to go");
			cast(player, 8);
			helper.assertFalse(helper.getBlockState(HERE).getValue(EchoBlock.FADING), "Another casting should renew it");
		});
		helper.runAfterDelay(100, () -> helper.assertBlockPresent(EchoBlock.ECHO, HERE));
		helper.runAfterDelay(140, () -> {
			helper.assertBlockPresent(Blocks.AIR, HERE);
			player.discard();
			helper.succeed();
		});
	}

	/** The world forgets what it lost after a day, or when it's closed. */
	@GameTest(maxTicks = 200)
	public void anEchoIsRenewedEvenIfItsBlockIsForgotten(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		EchoBlock.place(helper.getLevel(), helper.absolutePos(HERE), Blocks.STONE.defaultBlockState(), 80);
		helper.runAfterDelay(50, () -> cast(player, 60));
		helper.runAfterDelay(100, () -> {
			helper.assertTrue(echo(helper, HERE).past().is(Blocks.STONE), "The echo itself knows what it's of");
			player.discard();
			helper.succeed();
		});
	}

	@GameTest
	public void castingsInOneTickAllCostHunger(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getFoodData().setFoodLevel(1);
		player.getFoodData().setSaturation(0);
		for (BlockPos pos : BlockPos.betweenClosed(3, 1, 3, 5, 3, 5)) {
			lose(helper, pos, Blocks.STONE);
		}
		for (int i = 0; i < 4; i++) {
			Casting.cast(new Spell(List.of(Symbol.YORE), Map.of(), 2, 1, 60, 0, 0), Origin.inHand(player));
		}
		long echoes = echoes(helper);
		helper.assertTrue(echoes == 5, "One point of food should be enough for 5 echoes, not " + echoes);
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void aPistonThatPullsBackLosesNothing(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lose(helper, HERE, Blocks.PISTON_HEAD);
		cast(player, 60);
		helper.assertBlockPresent(Blocks.AIR, HERE);
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void echoesDontCoverDrawings(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.setBlock(HERE.below(), Blocks.STONE);
		lose(helper, HERE, Blocks.STONE);
		lose(helper, HERE.east(), Blocks.STONE);
		ItemStack pen = new ItemStack(InkItems.PEN);
		pen.set(InkItems.INK, InkItems.FULL_PEN);
		player.setItemInHand(InteractionHand.MAIN_HAND, pen);
		Surfaces.draw(player, new Surface(helper.absolutePos(HERE.below()), Direction.UP), new Stroke(List.of(new Dot(0.3F, 0.3F), new Dot(0.7F, 0.7F))), false);
		helper.assertEntityPresent(Surfaces.INKWORK);
		Casting.cast(new Spell(List.of(Symbol.YORE), Map.of(), 2, 1, 60, 0, 0), Origin.inHand(player));
		helper.assertBlockPresent(Blocks.AIR, HERE);
		helper.assertBlockPresent(EchoBlock.ECHO, HERE.east());
		player.discard();
		helper.succeed();
	}

	private static long echoes(GameTestHelper helper) {
		return BlockPos.betweenClosedStream(3, 1, 3, 5, 3, 5).filter(pos -> helper.getBlockState(pos).is(EchoBlock.ECHO)).count();
	}

	@GameTest
	public void aRealBlockTakesThePlaceOfItsEcho(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lose(helper, HERE, Blocks.STONE);
		cast(player, 60);
		place(helper, player, Items.DIRT);
		helper.assertBlockPresent(EchoBlock.ECHO, HERE);
		place(helper, player, Items.STONE);
		helper.assertBlockPresent(Blocks.STONE, HERE);
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void echoesDropNothing(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lose(helper, HERE, Blocks.DIAMOND_BLOCK);
		cast(player, 60);
		helper.getLevel().destroyBlock(helper.absolutePos(HERE), true, player);
		helper.assertBlockPresent(Blocks.AIR, HERE);
		helper.assertEntityNotPresent(EntityTypes.ITEM);
		player.discard();
		helper.succeed();
	}

	@GameTest(environment = "inkmagic:no_block_changes")
	public void aGameRuleKeepsEchoesAway(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lose(helper, HERE, Blocks.STONE);
		cast(player, 60);
		helper.assertBlockPresent(Blocks.AIR, HERE);
		player.discard();
		helper.succeed();
	}

	private static void place(GameTestHelper helper, ServerPlayer player, Item item) {
		ItemStack stack = new ItemStack(item);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockPos at = helper.absolutePos(HERE);
		stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(0, 0, -0.5), Direction.NORTH, at, false)));
	}

	private static float fed(ServerPlayer player) {
		return player.getFoodData().getFoodLevel() + player.getFoodData().getSaturationLevel();
	}

	private static EchoEntity echo(GameTestHelper helper, BlockPos pos) {
		helper.assertBlockPresent(EchoBlock.ECHO, pos);
		return helper.getBlockEntity(pos, EchoEntity.class);
	}

	private static void lose(GameTestHelper helper, BlockPos pos, Block block) {
		helper.setBlock(pos, block);
		helper.setBlock(pos, Blocks.AIR);
	}

	private static void cast(ServerPlayer player, float seconds) {
		Casting.cast(new Spell(List.of(Symbol.YORE), Map.of(), 1, 1, seconds, 0, 0), Origin.inHand(player));
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 2.5)), 0, 20);
		return player;
	}
}
