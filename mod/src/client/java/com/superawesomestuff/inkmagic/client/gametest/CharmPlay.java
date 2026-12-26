package com.superawesomestuff.inkmagic.client.gametest;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.charm.Charm;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** A player jumps in mid-air with a gale on their boots. */
final class CharmPlay {
	private CharmPlay() {
	}

	static void play(ClientGameTestContext context, TestServerContext server, String where) {
		List<Stroke> strokes = new ArrayList<>();
		List<Dot> ring = new ArrayList<>();
		for (int i = 0; i <= 60; i++) {
			double angle = (Math.TAU - 0.4) * i / 60;
			ring.add(new Dot((float) (2047 + 2000 * Math.cos(angle)), (float) (2047 + 2000 * Math.sin(angle))));
		}
		strokes.add(new Stroke(ring));
		Symbol.GALE.shape.forEach(stroke -> strokes.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(2047 + dot.x() * 42, 2047 + dot.y() * 42)).toList())));
		double plain = jumpTwice(context);
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
			boots.set(InkItems.CHARM, new Charm(new PageDrawing(InkworkReader.VERSION, strokes), 0));
			player.setItemSlot(EquipmentSlot.FEET, boots);
		});
		context.waitTicks(10);
		double charmed = jumpTwice(context);
		if (plain > 1.4 || charmed < plain + 1) {
			throw new AssertionError("A second jump should only work with the charm: " + plain + " blocks high without and " + charmed + " with it (" + where + ")");
		}
		double ground = height(context);
		context.getInput().holdKeyFor(options -> options.keyJump, 30);
		if (height(context) > ground + 1.4) {
			throw new AssertionError("Holding the button from the ground on is only an ordinary jump (" + where + ")");
		}
		context.waitFor(minecraft -> minecraft.player.onGround());
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().connection.teleport(s.getPlayerList().getPlayers().getFirst().getX(), ground, s.getPlayerList().getPlayers().getFirst().getZ(), 0, -50));
		context.waitTicks(5);
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.waitTicks(4);
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.waitTicks(3);
		Pixels.shoot(context, "charm-" + where);
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(40);
		context.waitFor(minecraft -> minecraft.player.onGround());
		// A dedicated server kicks players who stay up for 80 ticks, unless it knows that a spell is what holds them.
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.waitTicks(5);
		context.getInput().holdKeyFor(options -> options.keyJump, 120);
		if (context.computeOnClient(minecraft -> minecraft.player == null)) {
			throw new AssertionError("The player was kicked for flying with their boots (" + where + ")");
		}
		double top = height(context);
		if (top < ground + 20) {
			throw new AssertionError("Boots should carry a player up: from " + ground + " to " + top + " (" + where + ")");
		}
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			player.resetFallDistance();
			player.teleportTo(player.getX(), ground, player.getZ());
		});
		context.waitTicks(5);
		context.waitFor(minecraft -> minecraft.player.onGround() && minecraft.player.isAlive());
		context.waitTicks(20);
		double one = shockedUp(context, server, 1), two = shockedUp(context, server, 2);
		if (one < 0.5 || two < one * 2) {
			throw new AssertionError("Spells that hurt should still lift, and add up in one tick: " + one + " and " + two + " blocks high (" + where + ")");
		}
	}

	/** Returns how high the player got. */
	private static double jumpTwice(ClientGameTestContext context) {
		double ground = height(context), highest = ground;
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		for (int i = 0; i < 40; i++) {
			context.waitTick();
			highest = Math.max(highest, height(context));
			if (i == 5) {
				context.getInput().holdKeyFor(options -> options.keyJump, 2);
			}
		}
		return highest - ground;
	}

	/** Casts a volt with lofts under the player's feet. */
	private static double shockedUp(ClientGameTestContext context, TestServerContext server, int times) {
		double ground = height(context), highest = ground;
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			GameType before = player.gameMode();
			player.setGameMode(GameType.SURVIVAL);
			player.setHealth(player.getMaxHealth());
			Spell spell = new Spell(List.of(Symbol.VOLT), Map.of(Symbol.LOFT, 2F), 1, 1, 60, 0, 0);
			for (int i = 0; i < times; i++) {
				Casting.cast(spell, new Origin(player.level(), player, player.position(), new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), false));
			}
			if (player.getHealth() >= player.getMaxHealth()) {
				throw new AssertionError("The volt should hurt, or this proves nothing");
			}
			player.setGameMode(before);
		});
		for (int i = 0; i < 40; i++) {
			context.waitTick();
			highest = Math.max(highest, height(context));
		}
		return highest - ground;
	}

	private static double height(ClientGameTestContext context) {
		return context.computeOnClient(minecraft -> minecraft.player.getY());
	}
}
