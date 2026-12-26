package com.superawesomestuff.inkmagic.reading;

/**
 * The circle around an inkwork.
 *
 * @param roundness 1 is a perfect circle and 0 is as rough as a ring can be
 * @param gap the widest opening, in radians
 * @param gapAt the direction of the middle of that opening from the centre, in radians
 */
public record Ring(Dot centre, float radius, float roundness, float gap, float gapAt) {
	/** About 7 degrees: a slip of the hand, not an opening left on purpose. */
	private static final float SLIP = 0.12F;
	/** A square is at 0. */
	private static final float ROUND = 0.35F;
	/** How far from the ring's edge a line drawn to it may end, in radii. It may stop short, or overshoot into the ring. */
	private static final float MISS = 0.25F;

	/** Rounder than a square, whatever hand drew it. */
	boolean isRound() {
		return this.roundness >= ROUND;
	}

	/** From the ring's edge. */
	float distanceTo(Dot dot) {
		return Math.abs(this.centre.distanceTo(dot) - this.radius);
	}

	boolean isNear(Dot end) {
		return this.distanceTo(end) <= MISS * this.radius;
	}

	/** Whether a stroke goes from this ring to another beside it, and isn't a mark in one of them that is near both. */
	boolean isJoinedTo(Ring other, Stroke line) {
		Dot start = line.dots().getFirst(), end = line.dots().getLast();
		float gap = this.centre.distanceTo(other.centre) - this.radius - other.radius;
		return this != other && line.length() > Math.max(gap, 0) / 2 && this.isNear(start) && other.isNear(end) && this.centre.distanceTo(end) > this.radius && other.centre.distanceTo(start) > other.radius;
	}

	public boolean closed() {
		return this.gap <= SLIP;
	}
}
