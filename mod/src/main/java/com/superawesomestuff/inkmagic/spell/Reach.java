package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.reading.Symbol;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The space a spell fills: everything within {@code width} of the line from {@code from} to {@code to}, but not within
 * {@code hollow} of it.
 */
record Reach(Vec3 from, Vec3 to, float width, float hollow) {
	static final float LONGEST = 32, WIDEST = 8;

	static Reach of(Spell spell, Vec3 at, Vec3 aim) {
		float lance = Math.abs(spell.amount(Symbol.LANCE)), bloom = spell.amount(Symbol.BLOOM), knot = spell.amount(Symbol.KNOT);
		float length = lance == 0 ? 0 : Math.min(LONGEST, 5 * spell.power() * (float) Math.sqrt(lance));
		float width = (0.75F + 0.35F * spell.power()) * (lance == 0 ? 1 : 0.6F);
		if (bloom != 0) {
			width += spell.power() * (float) Math.sqrt(Math.abs(bloom));
		}
		// A knot packs the same magic into less space.
		width = Math.min(WIDEST, width * (float) Math.pow(0.8, knot));
		Vec3 from = lance == 0 ? at.add(aim.scale(bloom == 0 ? width : 0)) : at;
		return new Reach(from, from.add(aim.scale(length)), width, bloom < 0 ? Math.max(0, width - 1.2F) : 0);
	}

	Vec3 nearestOnLine(Vec3 point) {
		Vec3 line = this.to.subtract(this.from);
		double square = line.lengthSqr();
		double t = square == 0 ? 0 : Math.clamp(point.subtract(this.from).dot(line) / square, 0, 1);
		return this.from.add(line.scale(t));
	}

	boolean contains(Vec3 point) {
		double distance = point.distanceTo(this.nearestOnLine(point));
		return distance <= this.width && distance >= this.hollow;
	}

	AABB box() {
		return new AABB(this.from, this.to).inflate(this.width);
	}
}
