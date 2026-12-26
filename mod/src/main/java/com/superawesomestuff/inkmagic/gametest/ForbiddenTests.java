package com.superawesomestuff.inkmagic.gametest;

import com.mojang.authlib.GameProfile;
import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.copybook.Copybook;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** Forbidden hearts, and the game rules. */
public class ForbiddenTests {
	@GameTest
	public void marrowHealsWithTheCastersOwnHealth(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(4.9, 2, 4.5));
		pig.setHealth(2);
		zombie.setHealth(5);
		cast(helper, player, Symbol.MARROW, 0);
		helper.assertTrue(pig.getHealth() == 7 && player.getHealth() == 15, "Five health should move from the player, now at " + player.getHealth() + ", to the pig, now at " + pig.getHealth());
		helper.assertTrue(zombie.getHealth() == 5, "The dead have no life to mend");
		cast(helper, player, Symbol.MARROW, 0);
		helper.assertTrue(pig.getHealth() == 10 && player.getHealth() == 12, "The pig only takes what it's missing");
		cast(helper, player, Symbol.MARROW, 0);
		helper.assertTrue(player.getHealth() == 12, "A healthy pig costs nothing");
		pig.setHealth(1);
		player.setHealth(3);
		cast(helper, player, Symbol.MARROW, 0);
		helper.assertTrue(player.getHealth() == 1 && pig.getHealth() == 3, "It should stop before it kills its caster, not leave " + player.getHealth());
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void harshMarrowWoundsForHalfThePrice(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		cast(helper, player, Symbol.MARROW, -1);
		helper.assertTrue(pig.getHealth() == 5 && player.getHealth() == 17.5F, "The pig has " + pig.getHealth() + " left and the player " + player.getHealth());
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void harshMarrowCostsNoMoreThanItTakes(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		pig.setHealth(1);
		cast(helper, player, Symbol.MARROW, -1);
		helper.assertTrue(!pig.isAlive() && player.getHealth() == 19.5F, "One health of the pig's should cost half of one, and the player has " + player.getHealth());
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void harshMarrowKillsThroughArmourAndCostsWhatWasLost(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		pig.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1000, 0));
		cast(helper, player, Symbol.MARROW, -1);
		helper.assertTrue(pig.getHealth() == 6 && player.getHealth() == 18, "The pig has " + pig.getHealth() + " left, and the player should have paid half of what it lost and not have " + player.getHealth());
		for (int i = 0; i < 2; i++) {
			pig.damageCooldownTime = 0;
			cast(helper, player, Symbol.MARROW, -1);
		}
		helper.assertTrue(!pig.isAlive(), "The pig should be dead, not at " + pig.getHealth());
		player.discard();
		helper.succeed();
	}

	/** A totem gives new health, which isn't a reason to get the price back. */
	@GameTest
	public void harshMarrowCostsWhatATotemMadeUpFor(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		pig.setHealth(4);
		pig.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		cast(helper, player, Symbol.MARROW, -1);
		helper.assertTrue(pig.isAlive() && pig.getOffhandItem().isEmpty(), "The totem should have saved it");
		helper.assertTrue(player.getHealth() == 18, "Four health of the pig's should cost two, and the player has " + player.getHealth());
		player.discard();
		helper.succeed();
	}

	/** Several drawings that reach the same creature don't add up for ordinary hearts either. */
	@GameTest
	public void quickCastsWithMarrowDontAddUp(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		IronGolem golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(4.5, 2, 4.5));
		Spell spell = new Spell(List.of(Symbol.VOLT, Symbol.MARROW), Map.of(Symbol.HUSH, -1F), 1, 1, 60, 0, 0);
		Origin hand = Origin.inHand(player), wall = new Origin(hand.level(), player, hand.at(), hand.out(), hand.right(), hand.down(), false);
		Casting.cast(spell, wall);
		float once = golem.getHealth(), paid = player.getHealth();
		Casting.cast(spell, wall);
		helper.assertTrue(once < golem.getMaxHealth() && golem.getHealth() == once && player.getHealth() == paid, "The second drawing took " + (once - golem.getHealth()) + " more for " + (paid - player.getHealth()));
		player.discard();
		helper.succeed();
	}

	/** Guardians that sit still hit back. */
	@GameTest
	public void aCreatureThatHitsBackKillsInTheOrdinaryWay(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		player.getInventory().add(new ItemStack(Items.DIAMOND, 5));
		player.setHealth(4);
		helper.spawnWithNoFreeWill(EntityTypes.GUARDIAN, new Vec3(4.5, 2, 4.5));
		cast(helper, player, Symbol.MARROW, -1);
		helper.assertTrue(player.isDeadOrDying() && player.getInventory().countItem(Items.DIAMOND) == 0, "A dead player should drop their things, with " + player.getHealth() + " health left");
		helper.succeed();
	}

	@GameTest
	public void marrowAddsToTheHarmOfOtherHearts(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		IronGolem golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(4.5, 2, 4.5));
		float volt = harm(golem, player, Symbol.VOLT), marrow = harm(golem, player, Symbol.MARROW), both = harm(golem, player, Symbol.VOLT, Symbol.MARROW);
		helper.assertTrue(volt > 0 && marrow > 0 && Math.abs(both - volt - marrow) < 0.01F, "Volt took " + volt + ", Marrow " + marrow + " and both " + both);
		player.discard();
		helper.succeed();
	}

	private static float harm(IronGolem golem, ServerPlayer player, Symbol... hearts) {
		golem.setHealth(golem.getMaxHealth());
		golem.damageCooldownTime = 0;
		player.setHealth(20);
		Casting.cast(new Spell(List.of(hearts), Map.of(Symbol.HUSH, -1F), 1, 1, 60, 0, 0), Origin.inHand(player));
		return golem.getMaxHealth() - golem.getHealth();
	}

	@GameTest
	public void spectatorsDontPay(GameTestHelper helper) {
		// The players that tests make are always in creative mode, whatever they're set to.
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "spectator"), ClientInformation.createDefault()) {
			@Override
			public GameType gameMode() {
				return GameType.SPECTATOR;
			}
		};
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 3)), 0, 35);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		pig.setHealth(2);
		cast(helper, player, Symbol.MARROW, 0);
		helper.assertTrue(pig.getHealth() == 2 && player.getHealth() == 20, "A spectator's drawing should leave them alone");
		helper.succeed();
	}

	/** A team without friendly fire is as safe from each other as players are without PvP. */
	@GameTest
	public void marrowHealsFriendsButNeverWoundsThem(GameTestHelper helper) {
		ServerPlayer player = player(helper), friend = player(helper);
		friend.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
		friend.setHealth(10);
		Scoreboard scoreboard = helper.getLevel().getScoreboard();
		PlayerTeam team = scoreboard.addPlayerTeam("inkmagic_marrow");
		team.setAllowFriendlyFire(false);
		scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
		scoreboard.addPlayerToTeam(friend.getScoreboardName(), team);
		try {
			cast(helper, player, Symbol.MARROW, 0);
			helper.assertTrue(friend.getHealth() == 15, "A friend should be healed, not at " + friend.getHealth());
			float before = player.getHealth();
			cast(helper, player, Symbol.MARROW, -1);
			helper.assertTrue(friend.getHealth() == 15 && player.getHealth() == before, "A friend shouldn't be wounded");
		} finally {
			scoreboard.removePlayerTeam(team);
			player.discard();
			friend.discard();
		}
		helper.succeed();
	}

	@GameTest(environment = "inkmagic:no_forbidden_magic")
	public void aGameRuleTurnsForbiddenMagicOff(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		pig.setHealth(2);
		cast(helper, player, Symbol.MARROW, 0);
		helper.assertTrue(pig.getHealth() == 2 && player.getHealth() == 20, "Marrow should do nothing");
		Casting.cast(new Spell(List.of(Symbol.EMBER, Symbol.MARROW), Map.of(), 1, 1, 60, 0, 0), Origin.inHand(player));
		helper.assertTrue(pig.isOnFire() && pig.getHealth() <= 2, "The rest of a spell should still work");
		List<Stroke> mixed = new ArrayList<>(Drawings.symbol(Symbol.EMBER, -0.35, 0, 0.25, 0));
		mixed.addAll(Drawings.symbol(Symbol.MARROW, 0.35, 0, 0.25, 0));
		mixed.addAll(Drawings.ring(0));
		Inkwork inkwork = InkworkReader.read(mixed).getFirst();
		helper.assertTrue(inkwork.hearts().size() == 2, "Both hearts should be read, not " + inkwork.hearts());
		Copybook.learnFrom(player, inkwork);
		helper.assertFalse(Copybook.foundBy(player).contains(Symbol.MARROW), "A heart that did nothing teaches nothing");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(InkItems.SCORCHED_LEAF));
		player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
		helper.assertTrue(player.getMainHandItem().is(InkItems.SCORCHED_LEAF), "A leaf that teaches nothing useful here should stay");
		player.discard();
		helper.succeed();
	}

	@GameTest(environment = "inkmagic:no_block_changes")
	public void aGameRuleKeepsSpellsFromChangingBlocks(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos water = new BlockPos(4, 2, 4);
		helper.setBlock(water, Blocks.WATER);
		cast(helper, player, Symbol.RIME, 0);
		helper.assertBlockPresent(Blocks.WATER, water);
		player.discard();
		helper.succeed();
	}

	private static void cast(GameTestHelper helper, ServerPlayer player, Symbol heart, float hush) {
		Casting.cast(new Spell(List.of(heart), hush == 0 ? Map.of() : Map.of(Symbol.HUSH, hush), 1, 1, 60, 0, 0), Origin.inHand(player));
	}

	/** Looks down at the middle of the floor, from two blocks away. */
	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 3)), 0, 35);
		return player;
	}
}
