package com.superawesomestuff.inkmagic.copybook;

import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Goals that only name an outcome, and leave how to the player. Each is an advancement with one criterion, {@code done}, which
 * only this class gives.
 */
public enum Trials {
	FIRST_RING, STEADY_HAND, LAST_BLOW, BORROWED_WINGS, STANDING_ORDER;

	private static final float STEADY = 0.8F;
	private static final int STEADY_MARKS = 2, WINGS = 20, FAR = 64;
	/** 10 seconds: the longest that Ember burns is 7. */
	private static final int REMEMBERED = 200;
	private static final Map<LivingEntity, Touch> TOUCHED = new WeakHashMap<>();

	private record Touch(UUID caster, long time) {
	}

	static void cast(ServerPlayer caster, Inkwork inkwork) {
		if (!inkwork.hearts().isEmpty()) {
			FIRST_RING.pass(caster);
			if (inkwork.neatness() >= STEADY && inkwork.marks().size() >= STEADY_MARKS) {
				STEADY_HAND.pass(caster);
			}
		}
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
			Touch last = TOUCHED.remove(dead);
			// Fire and falls have nobody's name on them, and may well be what the spell did.
			if (last != null && source.getEntity() == null && dead.level().getGameTime() - last.time < REMEMBERED && dead.level().getPlayerByUUID(last.caster) instanceof ServerPlayer caster && caster.isAlive()) { // The reward would be lost with a dead player's things.
				LAST_BLOW.pass(caster);
			}
		});
	}

	/** A spell reaches a creature, before it does anything. */
	public static void touched(ServerPlayer caster, LivingEntity creature) {
		if (creature instanceof Enemy) {
			TOUCHED.put(creature, new Touch(caster.getUUID(), caster.level().getGameTime()));
		}
	}

	/** The harm of a spell took the last of a creature's health. */
	public static void struck(ServerPlayer caster, LivingEntity dead) {
		if (dead instanceof Enemy) {
			LAST_BLOW.pass(caster);
		}
	}

	/** A spell pushes a player upwards. */
	public static void lifted(ServerPlayer player) {
		Vec3 feet = player.position();
		if (player.level().clip(new ClipContext(feet, feet.subtract(0, WINGS, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player)).getType() == HitResult.Type.MISS) {
			BORROWED_WINGS.pass(player);
		}
	}

	/** A drawing on a block works by itself. */
	public static void worked(ServerPlayer scribe, Inkwork inkwork, Vec3 at) {
		if (!inkwork.hearts().isEmpty() && scribe.position().distanceTo(at) >= FAR) {
			STANDING_ORDER.pass(scribe);
		}
	}

	private void pass(ServerPlayer player) {
		AdvancementHolder trial = player.level().getServer().getAdvancements().get(Inkmagic.id("trials/" + this.name().toLowerCase(Locale.ROOT)));
		if (trial != null) { // A data pack may have taken it out.
			player.getAdvancements().award(trial, "done");
		}
	}
}
