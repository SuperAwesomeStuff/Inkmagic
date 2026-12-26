package com.superawesomestuff.inkmagic.gametest;

import static com.superawesomestuff.inkmagic.gametest.Drawings.Mark.out;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.charm.Charm;
import com.superawesomestuff.inkmagic.charm.Charms;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Push;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Pages fixed to items. */
public class CharmTests {
	@GameTest
	public void aPageIsSewnOnWithString(GameTestHelper helper) {
		ItemStack page = new ItemStack(InkItems.PAGE), boots = new ItemStack(Items.DIAMOND_BOOTS), string = new ItemStack(Items.STRING);
		page.set(InkItems.DRAWING, drawing(Symbol.GALE));
		boots.setDamageValue(7);
		ItemStack made = craft(helper, page, boots, string).orElse(ItemStack.EMPTY);
		helper.assertTrue(made.is(Items.DIAMOND_BOOTS) && made.getDamageValue() == 7 && made.get(InkItems.CHARM).drawing().equals(page.get(InkItems.DRAWING)), "The boots should have the page, not " + made);
		ItemStack other = new ItemStack(InkItems.PAGE);
		other.set(InkItems.DRAWING, drawing(Symbol.RIME));
		helper.assertTrue(craft(helper, other, made, string).orElseThrow().get(InkItems.CHARM).drawing().equals(other.get(InkItems.DRAWING)), "A new page should replace the old one");
		helper.assertTrue(craft(helper, new ItemStack(InkItems.PAGE), boots, string).isEmpty(), "An empty page is no charm");
		helper.assertTrue(craft(helper, page, new ItemStack(Items.DIRT), string).isEmpty(), "Dirt has no job to do");
		helper.assertTrue(craft(helper, page, boots).isEmpty(), "It takes string");
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void bootsJumpInMidAirAndWear(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemSlot(EquipmentSlot.FEET, charmed(Items.IRON_BOOTS, drawing(Symbol.GALE)));
		player.setOnGround(true);
		Charms.jump(player);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(player.getItemBySlot(EquipmentSlot.FEET).get(InkItems.CHARM).worn() == 0, "Boots on the ground should do nothing");
			player.setOnGround(false);
			player.setDeltaMovement(Vec3.ZERO);
			player.fallDistance = 9;
			Charms.jump(player);
			player.snapTo(player.position().subtract(0, 3, 0)); // They fall on before the tick ends. Gale forgives the fall only if it still reaches them.
			helper.succeedWhen(() -> {
				Charm charm = player.getItemBySlot(EquipmentSlot.FEET).get(InkItems.CHARM);
				helper.assertTrue(charm.worn() > 0 && charm.worn() < 0.1F, "One jump should wear the ink a little, not " + charm.worn());
				helper.assertTrue(player.fallDistance == 0, "The spell should reach the player where they are now");
				player.discard();
			});
		});
	}

	@GameTest
	public void pushesCatchAFallAndAddUp(GameTestHelper helper) {
		Vec3 once = new Push(new Vec3(0, 0.5, 0)).on(new Vec3(0.3, -0.8, 0)), twice = new Push(new Vec3(0, 0.5, 0)).on(once);
		helper.assertTrue(once.equals(new Vec3(0.3, 0.5, 0)) && twice.equals(new Vec3(0.3, 1, 0)), "Once " + once + ", twice " + twice);
		helper.succeed();
	}

	/** Another mod's tool that breaks a second block in answer to the first. */
	private static ServerPlayer digger;
	private static BlockPos alsoBroken;

	static {
		PlayerBlockBreakEvents.AFTER.register((level, breaker, pos, state, contents) -> {
			if (breaker == digger && !pos.equals(alsoBroken)) {
				digger.gameMode.destroyBlock(alsoBroken);
			}
		});
	}

	@GameTest(maxTicks = 200)
	public void aToolCastsAtTheBlockThatWasMined(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos mined = new BlockPos(1, 2, 4), other = new BlockPos(6, 2, 4), water = new BlockPos(1, 2, 5), otherWater = new BlockPos(6, 2, 5);
		for (BlockPos stone : List.of(mined, other)) {
			helper.setBlock(stone, Blocks.STONE);
		}
		for (BlockPos pool : List.of(water, otherWater)) {
			helper.setBlock(pool, Blocks.WATER);
		}
		player.setItemInHand(InteractionHand.MAIN_HAND, charmed(Items.IRON_PICKAXE, drawing(Symbol.RIME, out(Symbol.BLOOM))));
		digger = player;
		alsoBroken = helper.absolutePos(other);
		player.gameMode.destroyBlock(helper.absolutePos(mined));
		helper.assertBlockPresent(Blocks.AIR, other);
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.ICE, water);
			helper.assertBlockNotPresent(Blocks.ICE, otherWater);
			player.discard();
		});
	}

	@GameTest(maxTicks = 200)
	public void aToolCastsWhereItBreaksABlock(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos stone = new BlockPos(4, 2, 4), water = new BlockPos(4, 2, 5);
		helper.setBlock(stone, Blocks.STONE);
		helper.setBlock(water, Blocks.WATER);
		player.setItemInHand(InteractionHand.MAIN_HAND, charmed(Items.IRON_PICKAXE, drawing(Symbol.RIME, out(Symbol.BLOOM))));
		player.gameMode.destroyBlock(helper.absolutePos(stone));
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.ICE, water);
			player.discard();
		});
	}

	@GameTest(maxTicks = 200)
	public void aWeaponCastsOnceForEachBlow(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); // The spell has to reach what was struck, not where it flew to.
		player.setItemInHand(InteractionHand.MAIN_HAND, charmed(Items.WOODEN_SWORD, drawing(Symbol.EMBER)));
		player.attack(pig);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(pig.isOnFire(), "The pig should burn"))
			.thenIdle(40)
			.thenExecute(() -> {
				float worn = player.getMainHandItem().get(InkItems.CHARM).worn();
				helper.assertTrue(worn > 0 && worn < 0.02F, "The spell's own harm shouldn't set it off again, wearing " + worn);
				player.discard();
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 200)
	public void theHarmOfACharmAddsToTheBlow(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1024); // Every blow at full strength.
		Pig plain = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(1.5, 2, 4.5)), struck = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_SWORD));
		player.doTick();
		player.attack(plain);
		player.setItemInHand(InteractionHand.MAIN_HAND, charmed(Items.WOODEN_SWORD, drawing(Symbol.VOLT)));
		player.doTick();
		player.attack(struck);
		helper.succeedWhen(() -> {
			helper.assertTrue(plain.getHealth() < plain.getMaxHealth() - 2 && struck.getHealth() < plain.getHealth() - 1, "A plain blow left " + plain.getHealth() + " and a charmed one " + struck.getHealth());
			float left = struck.getHealth();
			struck.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 3);
			helper.assertTrue(struck.getHealth() == left, "The pause after the blow should still stop a weaker hit");
			player.discard();
		});
	}

	@GameTest(maxTicks = 200)
	public void aChargingSpearInTheOffHandCastsItsOwnCharm(GameTestHelper helper) {
		strikeFromTheOffHand(helper, Items.IRON_SPEAR, (player, spear) -> player.startUsingItem(InteractionHand.OFF_HAND));
	}

	@GameTest(maxTicks = 200)
	public void aSpinningTridentInTheOffHandCastsItsOwnCharm(GameTestHelper helper) {
		strikeFromTheOffHand(helper, Items.TRIDENT, (player, trident) -> player.startAutoSpinAttack(20, 8, trident));
	}

	private static void strikeFromTheOffHand(GameTestHelper helper, Item weapon, BiConsumer<ServerPlayer, ItemStack> start) {
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		player.setItemInHand(InteractionHand.MAIN_HAND, charmed(Items.IRON_SWORD, drawing(Symbol.EMBER)));
		player.setItemInHand(InteractionHand.OFF_HAND, charmed(weapon, drawing(Symbol.GLOW)));
		start.accept(player, player.getOffhandItem());
		pig.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1);
		helper.succeedWhen(() -> {
			helper.assertTrue(player.getOffhandItem().get(InkItems.CHARM).worn() > 0 && pig.hasEffect(MobEffects.GLOWING), "The weapon that struck should cast");
			helper.assertTrue(player.getMainHandItem().get(InkItems.CHARM).worn() == 0 && !pig.isOnFire(), "The sword did nothing");
			player.discard();
		});
	}

	@GameTest(maxTicks = 200)
	public void aKillingBlowCastsToo(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Pig weak = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5)), beside = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(5.2, 2, 4.5));
		weak.setHealth(0.01F);
		player.setItemInHand(InteractionHand.MAIN_HAND, charmed(Items.WOODEN_SWORD, drawing(Symbol.EMBER)));
		player.attack(weak);
		helper.assertFalse(weak.isAlive(), "The blow should kill");
		helper.succeedWhen(() -> {
			helper.assertTrue(beside.isOnFire(), "The spell should still reach the pig beside it");
			player.discard();
		});
	}

	@GameTest(maxTicks = 200)
	public void aShieldCastsWhenItStopsABlow(GameTestHelper helper) {
		stopABlow(helper, ItemStack.EMPTY);
	}

	@GameTest(maxTicks = 200)
	public void aShieldCastsEvenIfAnAxeKnocksItDown(GameTestHelper helper) {
		stopABlow(helper, new ItemStack(Items.IRON_AXE));
	}

	private static void stopABlow(GameTestHelper helper, ItemStack weapon) {
		ServerPlayer player = player(helper);
		Vindicator attacker = helper.spawnWithNoFreeWill(EntityTypes.VINDICATOR, new Vec3(4.5, 2, 4));
		attacker.setItemSlot(EquipmentSlot.MAINHAND, weapon);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket()); // Nothing can hurt a player who is still loading.
		player.setItemInHand(InteractionHand.OFF_HAND, charmed(Items.SHIELD, drawing(Symbol.EMBER)));
		player.startUsingItem(InteractionHand.OFF_HAND);
		helper.startSequence()
			.thenWaitUntil(() -> {
				player.doTick(); // Nothing else ticks a mock player, and a shield takes a moment to come up.
				helper.assertTrue(player.isBlocking(), "The shield should be up");
			})
			.thenExecute(() -> {
				helper.assertFalse(attacker.isOnFire(), "Holding the shield up shouldn't cast");
				attacker.doHurtTarget(helper.getLevel(), player);
				helper.assertTrue(player.isBlocking() == weapon.isEmpty(), "Only an axe should knock the shield down");
			})
			.thenWaitUntil(() -> helper.assertTrue(attacker.isOnFire(), "The shield should set fire to what struck it"))
			.thenExecute(player::discard)
			.thenSucceed();
	}

	@GameTest(maxTicks = 200)
	public void wornInkLeavesThePlainItem(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack pick = charmed(Items.IRON_PICKAXE, drawing(Symbol.GLOW));
		pick.set(InkItems.CHARM, new Charm(pick.get(InkItems.CHARM).drawing(), 0.999F));
		player.setItemInHand(InteractionHand.MAIN_HAND, pick);
		helper.setBlock(new BlockPos(4, 2, 4), Blocks.STONE);
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 2, 4)));
		helper.succeedWhen(() -> {
			helper.assertTrue(player.getMainHandItem().is(Items.IRON_PICKAXE) && !player.getMainHandItem().has(InkItems.CHARM), "The ink should be used up and the pickaxe left");
			player.discard();
		});
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 2.5)), 0, 0);
		return player;
	}

	private static ItemStack charmed(Item item, PageDrawing drawing) {
		ItemStack stack = new ItemStack(item);
		stack.set(InkItems.CHARM, new Charm(drawing, 0));
		return stack;
	}

	/** A spell that fills a page, with its ring left open. */
	private static PageDrawing drawing(Symbol heart, Drawings.Mark... marks) {
		List<Stroke> strokes = new ArrayList<>(Drawings.spell(heart, marks));
		strokes.set(0, Drawings.ring(0.4).getFirst());
		return new PageDrawing(InkworkReader.VERSION, strokes.stream().map(stroke -> new Stroke(stroke.dots().stream()
			.map(dot -> new Dot(Math.round(dot.x() * PageDrawing.SIZE / 200), Math.round(dot.y() * PageDrawing.SIZE / 200))).toList())).toList());
	}

	private static Optional<ItemStack> craft(GameTestHelper helper, ItemStack... stacks) {
		CraftingInput input = CraftingInput.of(stacks.length, 1, List.of(stacks));
		Optional<RecipeHolder<CraftingRecipe>> recipe = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
		return recipe.map(found -> found.value().assemble(input));
	}
}
