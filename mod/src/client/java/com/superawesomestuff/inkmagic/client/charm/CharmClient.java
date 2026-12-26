package com.superawesomestuff.inkmagic.client.charm;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.charm.AirJump;
import com.superawesomestuff.inkmagic.charm.Charm;
import com.superawesomestuff.inkmagic.charm.Charms;
import com.superawesomestuff.inkmagic.charm.Job;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** What charms need from the player's own game: the jump button in mid-air, and lines in tooltips. */
public final class CharmClient {
	/** A little longer than the pause between two castings, or the server would skip some. */
	private static final int TICKS_BETWEEN_PUSHES = 6;
	private static boolean pressed, wasInAir;
	/** Ticks since the last push of a jump in mid-air whose button is still held, or below 0. */
	private static int flying = -1;

	private CharmClient() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(CharmClient::watchJump);
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			Charm charm = stack.get(InkItems.CHARM);
			if (charm != null) {
				lines.add(Component.translatable("inkmagic.charm", Math.round(100 * (1 - charm.worn()))).withStyle(ChatFormatting.BLUE));
				for (Job job : Job.values()) {
					if (job.suits(stack)) {
						lines.add(Component.translatable(job.translationKey()).withStyle(ChatFormatting.GRAY));
					}
				}
			}
		});
	}

	private static void watchJump(Minecraft minecraft) {
		if (minecraft.player == null) {
			return;
		}
		boolean now = minecraft.player.input.keyPresses.jump();
		// The press that leaves the ground is an ordinary jump, and holding that one does nothing more.
		if (!now || !Charms.canJump(minecraft.player)) {
			flying = -1;
		} else if (!pressed && wasInAir || flying >= 0 && ++flying >= TICKS_BETWEEN_PUSHES) {
			flying = 0;
			ClientPlayNetworking.send(new AirJump());
		}
		pressed = now;
		wasInAir = !minecraft.player.onGround();
	}
}
