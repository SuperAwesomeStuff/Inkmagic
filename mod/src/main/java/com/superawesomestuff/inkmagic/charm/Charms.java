package com.superawesomestuff.inkmagic.charm;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.copybook.Copybook;
import com.superawesomestuff.inkmagic.mixin.LastHurtAccessor;
import com.superawesomestuff.inkmagic.page.Flare;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import com.superawesomestuff.inkmagic.threshold.Thresholds;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Pages fixed to items. A page is kept with its ring open, and the item closes it for a moment whenever it does its job. */
public final class Charms {
	/** Other mods' tools can break many blocks at once, and nobody jumps faster. */
	/** Seen from further away than a page in the hand. */
	private static final float FLARE_SIZE = 2;
	private static final int TICKS_BETWEEN = 5;
	/** On a block a spell acts for as long as its ink lasts. On an item, each time counts as this much of that. */
	private static final float SECONDS_A_TIME = 5;
	private static final Identifier FIRST = Inkmagic.id("first");
	/** Cast at the end of the tick, because a spell in the middle of a blow or of mining a block would disturb the rest of it. */
	private static final List<Runnable> SET_OFF = new ArrayList<>();
	private static final Map<ServerPlayer, Map<Job, Long>> LAST = new WeakHashMap<>();

	private Charms() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Inkmagic.id("charm"), CharmRecipe.SERIALIZER);
		PayloadTypeRegistry.serverboundPlay().register(AirJump.TYPE, AirJump.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AirJump.TYPE, (packet, context) -> jump(context.player()));
		// A tool from another mod may answer a broken block by breaking more. Going first finds the one the player mined.
		PlayerBlockBreakEvents.AFTER.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
		PlayerBlockBreakEvents.AFTER.register(FIRST, (level, breaker, pos, state, contents) -> {
			if (breaker instanceof ServerPlayer player) {
				setOff(player, player.getMainHandItem(), Job.BREAK, () -> struck(player, Vec3.atCenterOf(pos)), null);
			}
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((hurt, source, dealt, taken, blocked) -> {
			if (!blocked) {
				hit(hurt, source);
			}
			if (blocked && hurt instanceof ServerPlayer player) {
				// Not the item in use: an axe has already knocked the shield down.
				setOff(player, player.getItemInHand(player.getUsedItemHand()), Job.BLOCK, () -> facing(player, player.position().add(0, player.getBbHeight() * 0.6, 0).add(player.getLookAngle().scale(0.5)), player.getLookAngle(), true), null);
			}
		});
		// A blow that kills isn't in the event above.
		ServerLivingEntityEvents.AFTER_DEATH.register(Charms::hit);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			List<Runnable> now = List.copyOf(SET_OFF);
			SET_OFF.clear();
			now.forEach(Runnable::run);
		});
	}

	private static void hit(LivingEntity hurt, DamageSource source) {
		// Only a blow by hand. The spell of a charm hurts too, and would set itself off again.
		if (source.is(DamageTypeTags.IS_PLAYER_ATTACK) && source.getEntity() instanceof ServerPlayer player) {
			// A charging spear or a spinning trident may be in the other hand.
			ItemStack weapon = player.getUseItem().has(DataComponents.KINETIC_WEAPON) ? player.getUseItem() : player.getWeaponItem();
			setOff(player, weapon, Job.HIT, () -> struck(player, hurt.getBoundingBox().getCenter()), hurt);
		}
	}

	/** Whether the player's boots would do something if they jumped now. Runs on both sides. */
	public static boolean canJump(Player player) {
		return boots(player).has(InkItems.CHARM) && Job.JUMP.suits(boots(player)) && !player.onGround() && !player.isInWater() && !player.isInLava() && !player.onClimbable()
			&& !player.isPassenger() && !player.getAbilities().flying && !player.isFallFlying() && !player.isSpectator();
	}

	public static void jump(ServerPlayer player) {
		if (canJump(player)) {
			// The drawing is on the sole and pushes up. Its top points ahead, so marks there lean the jump forwards.
			setOff(player, boots(player), Job.JUMP, () -> facing(player, player.position(), new Vec3(0, 1, 0), false), null);
		}
	}

	private static ItemStack boots(Player player) {
		return player.getItemBySlot(EquipmentSlot.FEET);
	}

	/** Just in front of whatever the item struck, because a spell reaches out from its drawing and not back. */
	private static Origin struck(ServerPlayer player, Vec3 middle) {
		return facing(player, middle.subtract(player.getLookAngle().scale(0.75)), player.getLookAngle(), true);
	}

	/** A drawing that faces {@code out}, turned so that its right is the player's right. */
	private static Origin facing(ServerPlayer player, Vec3 at, Vec3 out, boolean held) {
		Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
		return new Origin(player.level(), player, at, out, right, out.y > 0.99 ? Vec3.directionFromRotation(0, player.getYRot()).scale(-1) : out.cross(right).normalize(), held);
	}

	/** @param origin worked out when the spell is cast, because a falling player would have left it behind by then */
	private static void setOff(ServerPlayer player, ItemStack item, Job job, Supplier<Origin> origin, @Nullable LivingEntity struck) {
		Charm charm = item.get(InkItems.CHARM);
		long now = player.level().getGameTime();
		Map<Job, Long> last = LAST.computeIfAbsent(player, any -> new EnumMap<>(Job.class));
		if (charm == null || !job.suits(item) || now - last.getOrDefault(job, Long.MIN_VALUE / 2) < TICKS_BETWEEN) {
			return;
		}
		last.put(job, now);
		ServerLevel level = player.level();
		SET_OFF.add(() -> cast(player, item, charm, level, origin, struck));
	}

	private static void cast(ServerPlayer player, ItemStack item, Charm charm, ServerLevel level, Supplier<Origin> origin, @Nullable LivingEntity struck) {
		if (Pages.isReading(player, charm.drawing())) {
			return; // Waiting could push out a page, which matters more than one use of a charm.
		}
		Pages.read(player, charm.drawing(), inkworks -> {
			// Reading takes a moment, and the item may be gone or have another charm by then.
			Charm still = item.get(InkItems.CHARM);
			if (still == null || !still.drawing().equals(charm.drawing()) || !player.isAlive() || player.level() != level || !Pages.explain(player, inkworks)) {
				return;
			}
			// The blow itself starts a pause that would swallow the harm of its own spell.
			int pause = struck == null ? 0 : struck.damageCooldownTime;
			float lastHurt = struck == null ? 0 : ((LastHurtAccessor) struck).inkmagic$getLastHurt();
			if (struck != null) {
				struck.damageCooldownTime = 0;
			}
			Flare.show(charm.drawing(), inkworks, origin.get(), FLARE_SIZE);
			float wear = 0;
			for (Inkwork inkwork : inkworks) {
				if (!inkwork.unreadable()) {
					Spell spell = Spell.of(inkwork, inkwork.radius() * PageDrawing.BLOCKS);
					Casting.cast(spell, origin.get());
					Thresholds.follow(player, inkwork);
					Copybook.learnFrom(player, inkwork);
					wear = Math.max(wear, SECONDS_A_TIME / spell.seconds());
				}
			}
			if (struck != null) {
				struck.damageCooldownTime = pause;
				((LastHurtAccessor) struck).inkmagic$setLastHurt(lastHurt);
			}
			if (player.hasInfiniteMaterials()) {
				return;
			}
			if (still.worn() + wear >= 1) {
				item.remove(InkItems.CHARM);
			} else {
				item.set(InkItems.CHARM, new Charm(still.drawing(), still.worn() + wear));
			}
		});
	}
}
