package com.superawesomestuff.inkmagic.gametest;

import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.out;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.copybook.Copybook;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Forbidden;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/** Finding symbols, and the trials. */
public class CopybookTests {
	@GameTest
	public void everyLeafTeachesSomethingNew(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		int known = Copybook.foundBy(player).size(), missing = Symbol.values().length - Forbidden.HEARTS.size() - known;
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(InkItems.LOOSE_LEAF, 16));
		for (int i = 1; i <= missing; i++) {
			read(player);
			helper.assertTrue(Copybook.foundBy(player).size() == known + i && player.getMainHandItem().getCount() == 16 - i, "Leaf " + i + " should teach one symbol and be used up");
		}
		read(player);
		helper.assertTrue(player.getMainHandItem().getCount() == 16 - missing, "A leaf with nothing new should stay");
		helper.assertTrue(Collections.disjoint(Copybook.foundBy(player), Forbidden.HEARTS), "Ordinary leaves don't speak of forbidden magic");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(InkItems.SCORCHED_LEAF, 16));
		for (int i = 0; i < Forbidden.HEARTS.size(); i++) {
			read(player);
		}
		helper.assertTrue(Copybook.foundBy(player).size() == Symbol.values().length, "Scorched ones teach all of it");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void aCopybookIsSaved(GameTestHelper helper) {
		ServerPlayer player = player(helper), later = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(InkItems.LOOSE_LEAF, 3));
		for (int i = 0; i < 3; i++) {
			read(player);
		}
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
		player.saveWithoutId(out);
		later.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), out.buildResult()));
		helper.assertTrue(Copybook.foundBy(player).size() == 7 && Copybook.foundBy(later).equals(Copybook.foundBy(player)), "Saved " + Copybook.foundBy(player) + " and got " + Copybook.foundBy(later));
		player.discard();
		later.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void castingTeachesWhatWasDrawn(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.assertFalse(Copybook.foundBy(player).contains(Symbol.GLOW), "This test needs a symbol that nobody starts with");
		cast(player, Drawings.spell(Symbol.GLOW, out(Symbol.TARRY)));
		helper.succeedWhen(() -> {
			helper.assertTrue(Copybook.foundBy(player).containsAll(Set.of(Symbol.GLOW, Symbol.TARRY)), "Both symbols should be in the copybook");
			helper.assertTrue(passed(player, "first_ring") && !passed(player, "steady_hand"), "A first spell with one mark passes the first trial only");
			helper.assertTrue(player.getInventory().countItem(InkItems.LOOSE_LEAF) == 1, "The trial should give a leaf");
			player.discard();
		});
	}

	@GameTest(maxTicks = 200)
	public void aNeatSpellWithTwoMarksPassesTheSteadyHand(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		cast(player, Drawings.spell(Symbol.GLOW, out(Symbol.LANCE), out(Symbol.LANCE)));
		helper.succeedWhen(() -> {
			helper.assertTrue(passed(player, "steady_hand"), "It's as neat as can be");
			player.discard();
		});
	}

	@GameTest
	public void aSpellThatKillsAMonsterPassesTheLastBlow(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(4.5, 2, 4.5));
		volt(player, zombie.position(), 0);
		helper.assertTrue(zombie.isAlive() && !passed(player, "last_blow"), "One volt doesn't kill a healthy zombie");
		zombie.setHealth(0.5F);
		zombie.damageCooldownTime = 0;
		volt(player, zombie.position(), 0);
		helper.assertTrue(!zombie.isAlive() && passed(player, "last_blow"), "The spell took the last of its health");
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 300)
	public void aMonsterThatBurnsToDeathCountsToo(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(4.5, 2, 4.5));
		zombie.setHealth(1.5F);
		Casting.cast(new Spell(List.of(Symbol.EMBER), Map.of(), 1, 1, 60, 0, 0),
			new Origin(player.level(), player, zombie.position(), new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), false));
		helper.assertTrue(zombie.isAlive(), "The spell alone shouldn't kill it, or this proves nothing");
		helper.succeedWhen(() -> {
			helper.assertTrue(!zombie.isAlive() && passed(player, "last_blow"), "The fire was the spell's");
			player.discard();
		});
	}

	@GameTest
	public void wingsWorkUnderARoof(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.snapTo(player.position().add(0, 40, 0));
		BlockPos roof = player.blockPosition().above(10);
		helper.getLevel().setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
		volt(player, player.position(), 1);
		helper.getLevel().setBlockAndUpdate(roof, Blocks.AIR.defaultBlockState());
		helper.assertTrue(passed(player, "borrowed_wings"), "The ground under them counts, not the roof");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void aPushHighUpPassesBorrowedWings(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		volt(player, player.position(), 1);
		helper.assertFalse(passed(player, "borrowed_wings"), "Not from the ground");
		player.snapTo(player.position().add(0, 40, 0));
		volt(player, player.position(), 1);
		helper.assertTrue(passed(player, "borrowed_wings"), "40 blocks up is high enough");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void everyTrialHasItsAdvancementAndReward(GameTestHelper helper) {
		for (String trial : List.of("first_ring", "steady_hand", "last_blow", "borrowed_wings", "standing_order")) {
			AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(Inkmagic.id("trials/" + trial));
			helper.assertTrue(holder != null && holder.value().criteria().keySet().equals(Set.of("done")), trial + " needs an advancement with the criterion that the code gives");
			LootTable reward = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Inkmagic.id("trials/" + trial)));
			helper.assertTrue(reward != LootTable.EMPTY, trial + " needs a reward");
		}
		helper.succeed();
	}

	@GameTest
	public void everySymbolHasANameAndAMeaning(GameTestHelper helper) {
		for (Symbol symbol : Symbol.values()) {
			for (Component text : List.of(Copybook.name(symbol), Copybook.meaning(symbol))) {
				helper.assertFalse(text.getString().startsWith("inkmagic."), "No text for " + text.getString());
			}
		}
		helper.succeed();
	}

	static boolean passed(ServerPlayer player, String trial) {
		return player.getAdvancements().getOrStartProgress(player.level().getServer().getAdvancements().get(Inkmagic.id("trials/" + trial))).isDone();
	}

	private static void volt(ServerPlayer caster, Vec3 at, float loft) {
		Casting.cast(new Spell(List.of(Symbol.VOLT), loft == 0 ? Map.of() : Map.of(Symbol.LOFT, loft), 1, 1, 60, 0, 0),
			new Origin(caster.level(), caster, at, new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), false));
	}

	private static void read(ServerPlayer player) {
		player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
	}

	private static void cast(ServerPlayer player, List<Stroke> drawing) {
		ItemStack page = new ItemStack(InkItems.PAGE);
		page.set(InkItems.DRAWING, new PageDrawing(InkworkReader.VERSION, drawing.stream()
			.map(stroke -> new Stroke(stroke.dots().stream().map(dot -> new Dot(Math.round(dot.x() * 20 + 47), Math.round(dot.y() * 20 + 47))).toList())).toList()));
		player.setItemInHand(InteractionHand.MAIN_HAND, page);
		Pages.finish(player, page);
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 1.5)), 180, 0);
		return player;
	}
}
