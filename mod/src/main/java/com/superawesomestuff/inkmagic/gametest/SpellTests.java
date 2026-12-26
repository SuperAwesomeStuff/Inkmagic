package com.superawesomestuff.inkmagic.gametest;

import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.in;
import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.out;
import static com.superawesomestuff.inkmagic.gametest.Drawings.spell;

import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import com.superawesomestuff.inkmagic.surface.Surface;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** What spells do, from the drawing to the world. Each is cast from the middle of the west side, towards the east. */
public class SpellTests {
	private static final float PAGE = 0.25F;

	@GameTest
	public void biggerRingsAreStrongerWithLessGainEachTime(GameTestHelper helper) {
		float small = read(spell(Symbol.GALE), PAGE).power(), middle = read(spell(Symbol.GALE), 1).power(), big = read(spell(Symbol.GALE), 1.75F).power();
		helper.assertTrue(small < middle && middle < big && big - middle < middle - small, small + ", " + middle + ", " + big);
		helper.assertTrue(read(spell(Symbol.GALE), 1000).power() == Spell.MOST_POWER, "Power should have a limit");
		helper.succeed();
	}

	@GameTest
	public void evenMarksDontLeanAndOneMarkDoes(GameTestHelper helper) {
		Spell even = read(spell(Symbol.GALE, out(Symbol.LANCE), out(Symbol.LANCE), out(Symbol.LANCE), out(Symbol.LANCE)), PAGE);
		helper.assertTrue(Math.hypot(even.leanX(), even.leanY()) < 0.05, "Four even marks lean " + even.leanX() + ", " + even.leanY());
		helper.assertTrue(read(spell(Symbol.GALE, out(Symbol.LANCE)), PAGE).leanY() < -0.9F, "One mark at the top should lean up");
		helper.succeed();
	}

	@GameTest
	public void tarryLastsLongerAndIsGentler(GameTestHelper helper) {
		Spell plain = read(spell(Symbol.EMBER), PAGE), tarry = read(spell(Symbol.EMBER, out(Symbol.TARRY)), PAGE), brief = read(spell(Symbol.EMBER, in(Symbol.TARRY)), PAGE);
		helper.assertTrue(tarry.seconds() > plain.seconds() && tarry.power() < plain.power(), "Tarry: " + tarry);
		helper.assertTrue(brief.seconds() < plain.seconds() && brief.power() > plain.power(), "Reversed tarry: " + brief);
		helper.succeed();
	}

	@GameTest
	public void aGaleLancePushesAndReversedItPulls(GameTestHelper helper) {
		Pig pushed = pig(helper);
		cast(helper, spell(Symbol.GALE, out(Symbol.LANCE), out(Symbol.LANCE)));
		helper.assertTrue(pushed.getDeltaMovement().x > 0.3, "Should fly away from the caster: " + pushed.getDeltaMovement());
		pushed.discard();
		Pig pulled = pig(helper);
		cast(helper, spell(Symbol.GALE, in(Symbol.LANCE), in(Symbol.LANCE)));
		helper.assertTrue(pulled.getDeltaMovement().x < -0.3, "Should fly towards the caster: " + pulled.getDeltaMovement());
		helper.succeed();
	}

	@GameTest
	public void loftLifts(GameTestHelper helper) {
		Pig pig = pig(helper);
		cast(helper, spell(Symbol.GALE, out(Symbol.LANCE), out(Symbol.LOFT), out(Symbol.LANCE), out(Symbol.LOFT)));
		helper.assertTrue(pig.getDeltaMovement().y > 0.3, "Should go up: " + pig.getDeltaMovement());
		helper.succeed();
	}

	@GameTest
	public void hushTakesTheHarmOutOfFire(GameTestHelper helper) {
		Pig warmed = pig(helper);
		cast(helper, spell(Symbol.EMBER, out(Symbol.LANCE), out(Symbol.HUSH), out(Symbol.LANCE), out(Symbol.HUSH)));
		helper.assertTrue(!warmed.isOnFire() && warmed.getHealth() == warmed.getMaxHealth(), "Hushed fire shouldn't hurt");
		warmed.discard();
		Pig burned = pig(helper);
		cast(helper, spell(Symbol.EMBER, out(Symbol.LANCE), out(Symbol.LANCE)));
		helper.assertTrue(burned.isOnFire() && burned.getHealth() < burned.getMaxHealth(), "Fire should hurt");
		helper.succeed();
	}

	@GameTest
	public void rimeFreezesWaterAndEmberMeltsIt(GameTestHelper helper) {
		BlockPos water = new BlockPos(3, 2, 4);
		helper.setBlock(water, Blocks.WATER);
		cast(helper, spell(Symbol.RIME, out(Symbol.LANCE), out(Symbol.LANCE)));
		helper.assertBlockPresent(Blocks.ICE, water);
		cast(helper, spell(Symbol.EMBER, out(Symbol.LANCE), out(Symbol.LANCE)));
		helper.assertBlockPresent(Blocks.WATER, water);
		helper.succeed();
	}

	@GameTest
	public void aLatticeBuildsAndReversedItUnbuilds(GameTestHelper helper) {
		BlockPos ahead = new BlockPos(3, 2, 4);
		cast(helper, spell(Symbol.RIME, out(Symbol.LANCE), out(Symbol.LATTICE), out(Symbol.LANCE), out(Symbol.LATTICE)));
		helper.assertBlockPresent(Blocks.PACKED_ICE, ahead);
		cast(helper, spell(Symbol.RIME, out(Symbol.LANCE), in(Symbol.LATTICE), out(Symbol.LANCE), in(Symbol.LATTICE)));
		helper.assertBlockPresent(Blocks.AIR, ahead);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void aLatticeOfTideFillsOnlyWhatHoldsWater(GameTestHelper helper) {
		basin(helper);
		tide(helper, 1);
		assertWater(helper, 18, "The hole should be full, and nothing above it");
		tide(helper, -1);
		assertWater(helper, 0, "Reversed, it should drain the hole");
		helper.setBlock(new BlockPos(2, 3, 4), Blocks.AIR);
		tide(helper, 1);
		assertWater(helper, 9, "With a gap in the upper wall only the lower half holds water");
		helper.runAfterDelay(40, () -> {
			assertWater(helper, 9, "And it should stay there");
			helper.succeed();
		});
	}

	/** The basin's own rim, and a wall above it. */
	@GameTest
	public void aDrawingBesideAPoolFillsAndDrainsIt(GameTestHelper helper) {
		basin(helper);
		for (Vec3 at : new Vec3[] {new Vec3(2.5, 4, 4.5), new Vec3(3, 5.5, 4.5)}) {
			Vec3 out = at.y == 4 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
			tide(helper, 1, Symbol.BLOOM, 2, at, out, false);
			assertWater(helper, 18, "The basin should be full from " + at);
			tide(helper, -1, Symbol.BLOOM, 2, at, out, false);
			assertWater(helper, 0, "The basin should be empty from " + at);
		}
		helper.succeed();
	}

	@GameTest
	public void waterStaysOffDrawings(GameTestHelper helper) {
		basin(helper);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)), 90, 0);
		player.setItemInHand(InteractionHand.MAIN_HAND, SurfaceTests.pen());
		Surfaces.draw(player, new Surface(helper.absolutePos(new BlockPos(2, 3, 4)), Direction.EAST), new Stroke(List.of(new Dot(0.3F, 0.3F), new Dot(0.7F, 0.7F))), false);
		player.discard();
		helper.assertTrue(SurfaceTests.drawings(helper).size() == 1, "The line should be drawn");
		tide(helper, 1);
		assertWater(helper, 9, "Only the half below the line should fill");
		helper.succeed();
	}

	/** The spell only just reaches the edges of the basin, so the snow isn't something it could fill. */
	@GameTest
	public void snowDoesntHoldWater(GameTestHelper helper) {
		basin(helper);
		BlockPos.betweenClosed(2, 2, 3, 2, 3, 5).forEach(pos -> helper.setBlock(pos, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, SnowLayerBlock.MAX_HEIGHT)));
		tide(helper, 1, Symbol.KNOT, -0.6F, new Vec3(4.5, 4.6, 4.5), new Vec3(0, -1, 0), true);
		assertWater(helper, 0, "Water would wash the wall away");
		helper.succeed();
	}

	private static void basin(GameTestHelper helper) {
		BlockPos.betweenClosed(2, 1, 2, 6, 3, 6).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
		BlockPos.betweenClosed(3, 2, 3, 5, 3, 5).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
	}

	/** From a page held above the basin. */
	private static void tide(GameTestHelper helper, float lattice) {
		tide(helper, lattice, Symbol.KNOT, -2, new Vec3(4.5, 5, 4.5), new Vec3(0, -1, 0), true);
	}

	private static void tide(GameTestHelper helper, float lattice, Symbol size, float amount, Vec3 at, Vec3 out, boolean held) {
		Casting.cast(new Spell(List.of(Symbol.TIDE), Map.of(Symbol.LATTICE, lattice, size, amount), 2, 1, 60, 0, 0),
			new Origin(helper.getLevel(), (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL), helper.absoluteVec(at), out, new Vec3(0, 0, 1), new Vec3(0, 0, 1).cross(out), held));
	}

	private static void assertWater(GameTestHelper helper, int blocks, String message) {
		long found = BlockPos.betweenClosedStream(0, 0, 0, 8, 7, 8).filter(pos -> helper.getBlockState(pos).is(Blocks.WATER)).count();
		helper.assertTrue(found == blocks, message + ": " + found + " blocks of water, not " + blocks);
	}

	@GameTest
	public void aSpellWithoutACasterChangesNoBlocks(GameTestHelper helper) {
		BlockPos water = new BlockPos(3, 2, 4);
		helper.setBlock(water, Blocks.WATER);
		Casting.cast(read(spell(Symbol.RIME, out(Symbol.LANCE), out(Symbol.LANCE)), PAGE), origin(helper, null));
		helper.assertBlockPresent(Blocks.WATER, water);
		helper.succeed();
	}

	@GameTest
	public void anEmptyRingOnlyPops(GameTestHelper helper) {
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 2, 4));
		cast(helper, Drawings.ring(0));
		helper.assertTrue(pig.getDeltaMovement().horizontalDistance() > 0.1 && pig.getHealth() == pig.getMaxHealth(), "Should push without harm");
		helper.succeed();
	}

	@GameTest
	public void decorationsStayOnTheWall(GameTestHelper helper) {
		BlockPos wall = new BlockPos(3, 2, 5);
		helper.setBlock(wall, Blocks.STONE);
		ItemFrame frame = new ItemFrame(helper.getLevel(), helper.absolutePos(wall.north()), Direction.NORTH);
		helper.getLevel().addFreshEntity(frame);
		cast(helper, spell(Symbol.GALE, out(Symbol.LANCE), out(Symbol.BLOOM), out(Symbol.LANCE), out(Symbol.BLOOM)));
		helper.assertTrue(frame.isAlive(), "A gust shouldn't knock an item frame down");
		helper.succeed();
	}

	/** Teams stand in for the PvP setting, which is one for the whole test server. The game checks both in the same place. */
	@GameTest
	public void spellsSpareWhoeverTheCasterCantHit(GameTestHelper helper) {
		ServerPlayer caster = helper.makeMockServerPlayerInLevel(), friend = helper.makeMockServerPlayerInLevel();
		friend.setGameMode(GameType.SURVIVAL);
		friend.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
		Scoreboard scoreboard = helper.getLevel().getScoreboard();
		PlayerTeam team = scoreboard.addPlayerTeam("inkmagic_test");
		team.setAllowFriendlyFire(false);
		scoreboard.addPlayerToTeam(caster.getScoreboardName(), team);
		scoreboard.addPlayerToTeam(friend.getScoreboardName(), team);
		try {
			for (Symbol heart : new Symbol[] {Symbol.EMBER, Symbol.LOAM, Symbol.RIME, Symbol.VOLT, Symbol.GALE}) {
				Casting.cast(read(spell(heart, out(Symbol.LANCE), out(Symbol.LANCE)), PAGE), origin(helper, caster));
				helper.assertTrue(friend.getHealth() == friend.getMaxHealth() && !friend.isOnFire() && friend.getTicksFrozen() == 0
					&& friend.getActiveEffects().isEmpty() && friend.getDeltaMovement().horizontalDistance() < 0.01, heart + " touched a team mate");
			}
		} finally {
			scoreboard.removePlayerTeam(team);
			caster.discard();
			friend.discard();
		}
		helper.succeed();
	}

	@GameTest
	public void everyHeartInAMixDoesItsPart(GameTestHelper helper) {
		Blaze blaze = helper.spawnWithNoFreeWill(EntityTypes.BLAZE, new BlockPos(4, 2, 4));
		List<Stroke> mix = new ArrayList<>(Drawings.ring(0));
		mix.addAll(Drawings.symbol(Symbol.EMBER, -0.25, 0, 0.35, 0));
		mix.addAll(Drawings.symbol(Symbol.RIME, 0.25, 0, 0.35, 0));
		mix.addAll(Drawings.symbol(Symbol.LANCE, 0, -0.7, 0.3, 0));
		mix.addAll(Drawings.symbol(Symbol.LANCE, 0, 0.7, 0.3, Math.PI));
		Spell spell = read(mix, PAGE);
		helper.assertTrue(spell.hearts().equals(List.of(Symbol.EMBER, Symbol.RIME)), "Should have two hearts: " + spell);
		cast(helper, mix);
		helper.assertTrue(blaze.getHealth() < blaze.getMaxHealth(), "Rime should hurt a blaze even beside ember");
		helper.succeed();
	}

	@GameTest
	public void twoHarmfulHeartsAddUpButTwoSpellsAtOnceDont(GameTestHelper helper) {
		float rime = harm(helper, 1, Symbol.RIME), volt = harm(helper, 1, Symbol.VOLT), both = harm(helper, 1, Symbol.RIME, Symbol.VOLT);
		helper.assertTrue(rime > 0 && volt > 0 && Math.abs(both - rime - volt) < 0.05F, "Rime " + rime + ", volt " + volt + ", both " + both);
		helper.assertTrue(Math.abs(harm(helper, 3, Symbol.VOLT) - volt) < 0.05F, "Three casts in one tick should hurt like one");
		helper.assertTrue(Math.abs(harm(helper, 3, Symbol.LOAM, Symbol.RIME) - harm(helper, 1, Symbol.LOAM, Symbol.RIME)) < 0.05F, "So should three casts of a mix");
		helper.succeed();
	}

	/** What it does to a pig that nothing else has hurt. Hearts are drawn at half size, side by side. */
	private static float harm(GameTestHelper helper, int casts, Symbol... hearts) {
		Pig pig = pig(helper);
		List<Stroke> drawing = new ArrayList<>(Drawings.ring(0));
		for (int i = 0; i < hearts.length; i++) {
			drawing.addAll(Drawings.symbol(hearts[i], hearts.length == 1 ? 0 : i * 0.5 - 0.25, 0, 0.35, 0));
		}
		drawing.addAll(Drawings.symbol(Symbol.LANCE, 0, -0.7, 0.3, 0));
		drawing.addAll(Drawings.symbol(Symbol.LANCE, 0, 0.7, 0.3, Math.PI));
		for (int i = 0; i < casts; i++) {
			cast(helper, drawing);
		}
		float harm = pig.getMaxHealth() - pig.getHealth();
		pig.discard();
		return harm;
	}

	@GameTest
	public void everyHeartPullsWithAReversedLance(GameTestHelper helper) {
		for (Symbol heart : Symbol.values()) {
			// The marks of a threshold are an address.
			if (heart.kind == Symbol.Kind.HEART && heart != Symbol.THRESHOLD) {
				Pig pig = pig(helper);
				cast(helper, spell(heart, in(Symbol.LANCE), in(Symbol.LANCE)));
				helper.assertTrue(pig.getDeltaMovement().x < -0.05, heart + " should pull: " + pig.getDeltaMovement());
				pig.discard();
			}
		}
		helper.succeed();
	}

	/** By as much as one ring with the area of both. */
	@GameTest
	public void joiningRingsMakesThemStronger(GameTestHelper helper) {
		for (boolean empty : new boolean[] {true, false}) {
			List<Stroke> strokes = new ArrayList<>(spell(Symbol.EMBER, out(Symbol.LANCE)));
			Spell alone = read(strokes, PAGE);
			for (Stroke stroke : empty ? Drawings.ring(0) : spell(Symbol.EMBER)) {
				strokes.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(230 + dot.x(), dot.y())).toList()));
			}
			strokes.add(new Stroke(List.of(new Dot(201, 100), new Dot(229, 100))));
			Inkwork joined = InkworkReader.read(strokes).getFirst();
			Spell both = Spell.of(joined, PAGE * joined.radius() / joined.ring().radius());
			helper.assertTrue(Math.abs(both.power() / alone.power() - Math.pow(2, 0.25)) < 0.03, "Twice the area should be 1.19 times the power, not " + both.power() / alone.power());
			helper.assertTrue(both.amount(Symbol.LANCE) == alone.amount(Symbol.LANCE), "The mark should count as before");
		}
		helper.succeed();
	}

	/** Two hearts in one ring: loam builds, and the other works on what it built. */
	@GameTest
	public void heartsWorkOnEachOthersLattice(GameTestHelper helper) {
		BlockPos ahead = new BlockPos(3, 2, 4);
		Map<Symbol, Block> made = Map.of(Symbol.EMBER, Blocks.TERRACOTTA, Symbol.TIDE, Blocks.MUD, Symbol.GALE, Blocks.PACKED_MUD);
		made.forEach((heart, block) -> {
			Spell one = read(spell(Symbol.LOAM, out(Symbol.LANCE), out(Symbol.LATTICE), out(Symbol.LANCE), out(Symbol.LATTICE)), PAGE);
			Spell both = new Spell(Stream.of(Symbol.LOAM, heart).sorted().toList(), one.marks(), one.power(), one.steadiness(), one.seconds(), one.leanX(), one.leanY());
			Casting.cast(both, origin(helper, (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL)));
			helper.assertBlockPresent(block, ahead);
			Map<Symbol, Float> reversed = new EnumMap<>(both.marks());
			reversed.put(Symbol.LATTICE, -2F);
			Casting.cast(new Spell(both.hearts(), reversed, one.power(), one.steadiness(), one.seconds(), one.leanX(), one.leanY()),
				origin(helper, (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL)));
			helper.assertBlockPresent(Blocks.AIR, ahead);
			for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 7, 6, 7)) {
				helper.setBlock(pos, Blocks.AIR);
			}
		});
		helper.setBlock(ahead, Blocks.SAND);
		helper.setBlock(ahead.below(), Blocks.STONE);
		cast(helper, spell(Symbol.VOLT, out(Symbol.LANCE), out(Symbol.LANCE)));
		helper.assertBlockPresent(Blocks.GLASS, ahead);
		helper.succeed();
	}

	@GameTest
	public void lightCanBeTakenAwayAgain(GameTestHelper helper) {
		BlockPos ahead = new BlockPos(3, 2, 4);
		cast(helper, spell(Symbol.GLOW, out(Symbol.LANCE), out(Symbol.LATTICE), out(Symbol.LANCE), out(Symbol.LATTICE)));
		helper.assertBlockPresent(Blocks.LIGHT, ahead);
		cast(helper, spell(Symbol.GLOW, out(Symbol.LANCE), in(Symbol.LATTICE), out(Symbol.LANCE), in(Symbol.LATTICE)));
		helper.assertBlockPresent(Blocks.AIR, ahead);
		helper.succeed();
	}

	@GameTest
	public void hushAlsoStopsBreaking(GameTestHelper helper) {
		BlockPos ahead = new BlockPos(3, 2, 4);
		helper.setBlock(ahead, Blocks.MOSS_BLOCK);
		cast(helper, spell(Symbol.VERDURE, out(Symbol.LANCE), in(Symbol.LATTICE), out(Symbol.LANCE), out(Symbol.HUSH)));
		helper.assertBlockPresent(Blocks.MOSS_BLOCK, ahead);
		helper.succeed();
	}

	@GameTest
	public void aRefusedBlockEventIsObeyed(GameTestHelper helper) {
		BlockPos water = new BlockPos(3, 2, 4), claimed = helper.absolutePos(water);
		helper.setBlock(water, Blocks.WATER);
		// A refusal is sent to the player, so this one needs a connection.
		ServerPlayer caster = helper.makeMockServerPlayerInLevel();
		CLAIMED.add(claimed);
		Casting.cast(read(spell(Symbol.RIME, out(Symbol.LANCE), out(Symbol.LANCE)), PAGE), origin(helper, caster));
		CLAIMED.remove(claimed);
		caster.discard();
		helper.assertBlockPresent(Blocks.WATER, water);
		helper.succeed();
	}

	/** Stands in for a mod that protects claims. */
	static final Set<BlockPos> CLAIMED = ConcurrentHashMap.newKeySet();

	static {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> !CLAIMED.contains(pos));
	}

	private static Pig pig(GameTestHelper helper) {
		return helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(4, 2, 4));
	}

	private static Spell read(List<Stroke> drawing, float radius) {
		return Spell.of(InkworkReader.read(drawing).getFirst(), radius);
	}

	private static void cast(GameTestHelper helper, List<Stroke> drawing) {
		Casting.cast(read(drawing, PAGE), origin(helper, (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL)));
	}

	private static Origin origin(GameTestHelper helper, ServerPlayer caster) {
		Vec3 at = helper.absoluteVec(new Vec3(1, 2.5, 4.5));
		return new Origin(helper.getLevel(), caster, at, new Vec3(1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, -1, 0), true);
	}
}
