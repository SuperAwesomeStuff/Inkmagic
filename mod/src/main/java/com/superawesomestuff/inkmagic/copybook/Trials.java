package com.superawesomestuff.inkmagic.copybook;

import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import java.util.Locale;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Goals that only name an outcome, and leave how to the player. Each is an advancement with one criterion, {@code done}, which
 * only this class gives.
 */
public enum Trials {
	FIRST_RING, STEADY_HAND, LAST_BLOW, BORROWED_WINGS, STANDING_ORDER;

	private static final float STEADY = 0.8F;
	private static final int STEADY_MARKS = 2, WINGS = 20, FAR = 64;

	static void cast(ServerPlayer caster, Inkwork inkwork) {
		if (!inkwork.hearts().isEmpty()) {
			FIRST_RING.pass(caster);
			if (inkwork.neatness() >= STEADY && inkwork.marks().size() >= STEADY_MARKS) {
				STEADY_HAND.pass(caster);
			}
		}
	}

	/** A spell took the last of a creature's health. */
	public static void struck(ServerPlayer caster, LivingEntity dead) {
		if (dead instanceof Enemy) {
			LAST_BLOW.pass(caster);
		}
	}

	/** A spell pushes a player upwards. */
	public static void lifted(ServerPlayer player) {
		if (player.getY() - player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, player.getBlockX(), player.getBlockZ()) >= WINGS) {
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
