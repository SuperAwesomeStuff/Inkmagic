package com.superawesomestuff.inkmagic.spell;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where a spell comes out of, and whose it is.
 *
 * @param caster decides what the spell may change. Without one it changes no blocks
 * @param out away from the drawing
 * @param right towards the right of the drawing
 * @param down towards the bottom of the drawing
 * @param held whether the caster holds the drawing, and so isn't in the way of their own spell
 */
public record Origin(ServerLevel level, @Nullable ServerPlayer caster, Vec3 at, Vec3 out, Vec3 right, Vec3 down, boolean held) {
	private static final Vec3 UP = new Vec3(0, 1, 0);

	/** A page held up in front of the caster. */
	public static Origin inHand(ServerPlayer caster) {
		Vec3 out = caster.getLookAngle();
		Vec3 right = out.cross(UP).lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, caster.getYRot() + 90) : out.cross(UP).normalize();
		return new Origin(caster.level(), caster, caster.getEyePosition().add(out.scale(0.6)), out, right, out.cross(right).normalize(), true);
	}

	/** Straight out, turned towards the side the drawing is heavier on. */
	Vec3 aim(Spell spell) {
		return this.out.add(this.right.scale(spell.leanX())).add(this.down.scale(spell.leanY())).normalize();
	}
}
