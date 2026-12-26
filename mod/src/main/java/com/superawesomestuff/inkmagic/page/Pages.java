package com.superawesomestuff.inkmagic.page;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.copybook.Copybook;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Forbidden;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import com.superawesomestuff.inkmagic.threshold.Thresholds;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Drawing on pages and casting from them. */
public final class Pages {
	/** Players whose drawing is being read, and what to read after it. */
	private static final Map<UUID, Optional<Runnable>> WAITING = new HashMap<>();

	/** The last drawings that were read. Charms read theirs again and again. */
	private static final Map<PageDrawing, List<Inkwork>> KNOWN = new LinkedHashMap<>(16, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<PageDrawing, List<Inkwork>> eldest) {
			return this.size() > MOST_KNOWN;
		}
	};
	private static final int MOST_KNOWN = 128;

	private Pages() {
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().registerLarge(SavePage.TYPE, SavePage.CODEC, 64 * 1024);
		ServerPlayNetworking.registerGlobalReceiver(SavePage.TYPE, (packet, context) -> save(context.player(), packet.drawing()));
	}

	/** The hand that holds a page while the other holds a pen. */
	public static Optional<InteractionHand> drawingHand(Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
			if (player.getItemInHand(hand).is(InkItems.PAGE) && player.getItemInHand(other).is(InkItems.PEN)) {
				return Optional.of(hand);
			}
		}
		return Optional.empty();
	}

	public static void save(ServerPlayer player, PageDrawing drawing) {
		Optional<InteractionHand> hand = drawingHand(player);
		if (hand.isEmpty() || player.isSpectator()) {
			return;
		}
		ItemStack held = player.getItemInHand(hand.get());
		PageDrawing before = held.getOrDefault(InkItems.DRAWING, PageDrawing.BLANK);
		PageDrawing after = new PageDrawing(InkworkReader.VERSION, drawing.strokes());
		if (after.equals(before) || !InkItems.spendInk(player, after.inkUsed() - before.inkUsed())) {
			return;
		}
		ItemStack drawn = held.copyWithCount(1), rest = held.copyWithCount(held.getCount() - 1);
		if (after.strokes().isEmpty()) {
			drawn.remove(InkItems.DRAWING);
		} else {
			drawn.set(InkItems.DRAWING, after);
		}
		// The drawn page stays in the hand, so that it can be cast from there.
		player.setItemInHand(hand.get(), drawn);
		if (!rest.isEmpty()) {
			player.getInventory().placeItemBackInInventory(rest, Prediction.SERVER_ONLY);
		}
		player.level().playSound(null, player, SoundEvents.INK_SAC_USE, SoundSource.PLAYERS, 0.5F, 1.4F);
		// Closing the ring casts the spell, so a page saved with a whole ring goes off at once.
		read(player, after, inkworks -> {
			List<Inkwork> closed = inkworks.stream().filter(Inkwork::closed).toList();
			if (inkworks.isEmpty() || !closed.isEmpty()) {
				cast(player, drawn, closed);
			}
		});
	}

	/** Draws the last of every ring and lets the spells go. */
	public static void finish(ServerPlayer player, ItemStack page) {
		PageDrawing drawing = page.get(InkItems.DRAWING);
		if (drawing != null) {
			read(player, drawing, inkworks -> cast(player, page, inkworks));
		}
	}

	/** Whether this drawing would have to wait for another of the player's to be read. */
	public static boolean isReading(ServerPlayer player, PageDrawing drawing) {
		return WAITING.containsKey(player.getUUID()) && !KNOWN.containsKey(drawing);
	}

	/**
	 * One at a time for each player, and the latest request waits. Reading is slow enough that anyone who kept asking could
	 * hold up the whole server. Only used on the server thread.
	 */
	public static void read(ServerPlayer player, PageDrawing drawing, Consumer<List<Inkwork>> then) {
		List<Inkwork> known = KNOWN.get(drawing);
		if (known != null) {
			then.accept(known);
			return;
		}
		if (WAITING.containsKey(player.getUUID())) {
			WAITING.put(player.getUUID(), Optional.of(() -> read(player, drawing, then)));
			return;
		}
		WAITING.put(player.getUUID(), Optional.empty());
		CompletableFuture.supplyAsync(() -> InkworkReader.read(drawing.strokes()), Util.backgroundExecutor()).whenCompleteAsync((inkworks, error) -> {
			Optional<Runnable> next = WAITING.remove(player.getUUID());
			try {
				if (error != null) {
					throw error;
				}
				KNOWN.put(drawing, inkworks);
				then.accept(inkworks);
			} catch (Throwable problem) {
				Inkmagic.LOGGER.error("Couldn't read or cast a drawing", problem);
			} finally {
				next.ifPresent(Runnable::run);
			}
		}, player.level().getServer());
	}

	/** Says why there's nothing to cast, if that's so. */
	public static boolean explain(ServerPlayer player, List<Inkwork> inkworks) {
		if (inkworks.stream().allMatch(Inkwork::unreadable)) {
			player.sendOverlayMessage(Component.translatable(inkworks.isEmpty() ? "inkmagic.page.no_ring" : "inkmagic.unreadable"));
			return false;
		}
		if (inkworks.stream().filter(inkwork -> !inkwork.unreadable()).allMatch(inkwork -> Forbidden.refuses(player.level(), inkwork.hearts().stream().map(Inkwork.Sign::symbol).toList()))) {
			player.sendOverlayMessage(Forbidden.refusal());
			return false;
		}
		List<Component> nowhere = inkworks.stream().filter(inkwork -> Thresholds.onlyWaits(inkwork.hearts().stream().map(Inkwork.Sign::symbol).toList()))
			.map(inkwork -> Optional.ofNullable(Thresholds.refusal(player, inkwork))).flatMap(Optional::stream).toList();
		if (nowhere.size() == inkworks.stream().filter(inkwork -> !inkwork.unreadable()).count()) {
			player.sendOverlayMessage(nowhere.getFirst());
			return false;
		}
		return true;
	}

	private static void cast(ServerPlayer player, ItemStack page, List<Inkwork> inkworks) {
		// The player may have thrown the page away or used it already while it was being read.
		if (!player.isAlive() || player.isSpectator() || page.isEmpty() || !player.getInventory().contains(stack -> stack == page) || !explain(player, inkworks)) {
			return;
		}
		Flare.show(page.getOrDefault(InkItems.DRAWING, PageDrawing.BLANK), inkworks, Origin.inHand(player), 1);
		page.shrink(1);
		for (Inkwork inkwork : inkworks) {
			if (!inkwork.unreadable()) {
				Casting.cast(Spell.of(inkwork, inkwork.radius() * PageDrawing.BLOCKS), Origin.inHand(player));
				Thresholds.follow(player, inkwork);
				Copybook.learnFrom(player, inkwork);
			}
		}
	}
}
