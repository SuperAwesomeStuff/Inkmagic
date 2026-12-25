package com.superawesomestuff.inkmagic.gametest;

import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.in;
import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.out;
import static com.superawesomestuff.inkmagic.gametest.Drawings.spell;

import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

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

	private static Pig pig(GameTestHelper helper) {
		return helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(4, 2, 4));
	}

	private static Spell read(List<Stroke> drawing, float radius) {
		return Spell.of(InkworkReader.read(drawing).orElseThrow(), radius);
	}

	private static void cast(GameTestHelper helper, List<Stroke> drawing) {
		Casting.cast(read(drawing, PAGE), origin(helper, (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL)));
	}

	private static Origin origin(GameTestHelper helper, ServerPlayer caster) {
		Vec3 at = helper.absoluteVec(new Vec3(1, 2.5, 4.5));
		return new Origin(helper.getLevel(), caster, at, new Vec3(1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, -1, 0));
	}
}
