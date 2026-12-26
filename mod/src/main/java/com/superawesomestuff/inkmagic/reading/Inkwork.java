package com.superawesomestuff.inkmagic.reading;

import java.util.List;
import java.util.stream.Stream;

/**
 * One spell in a drawing.
 *
 * @param ring the outer ring, and the biggest one if rings are joined
 * @param others rings inside it or joined to it. The spell waits until all of them are closed
 * @param radius of one ring with the area of all the joined ones
 * @param blots groups of strokes inside the rings that aren't clearly any symbol
 */
public record Inkwork(Ring ring, List<Ring> others, float radius, List<Sign> hearts, List<Sign> marks, List<Dot> blots) {
	private static final float MISS = 0.25F;

	/**
	 * A symbol where it was drawn.
	 *
	 * @param at from the centre of its own ring, in radii of that ring
	 * @param size its longest side, in radii of that ring, or less if the ring was joined to a bigger one
	 * @param outward for a mark, 1 points straight out of the ring, -1 straight at the heart and 0 sideways
	 * @param facing the direction a mark points on the drawing, in radians
	 */
	public record Sign(Symbol symbol, Dot at, float size, float outward, float facing, float clarity) {
		public boolean reversed() {
			return this.outward < -0.5F;
		}

		private Sign scaled(float by) {
			return new Sign(this.symbol, this.at, this.size * by, this.outward, this.facing, this.clarity);
		}
	}

	public boolean closed() {
		return this.rings().stream().allMatch(Ring::closed);
	}

	/** Loam starts with a square, which mustn't be taken for an empty ring. */
	boolean isRoughAndEmpty() {
		return this.isEmpty() && !this.ring.isRound();
	}

	boolean isEmpty() {
		return this.hearts.isEmpty() && this.marks.isEmpty();
	}

	/**
	 * How far a line from outside ends from the nearest of its rings. It may stop just short, or overshoot into the ring. Further
	 * off than that is infinitely far.
	 */
	float distanceTo(Dot end) {
		float nearest = Float.POSITIVE_INFINITY;
		for (Ring ring : this.rings()) {
			float off = Math.abs(ring.centre().distanceTo(end) - ring.radius());
			nearest = off <= MISS * ring.radius() ? Math.min(nearest, off) : nearest;
		}
		return nearest;
	}

	public List<Ring> rings() {
		return both(List.of(this.ring), this.others);
	}

	/**
	 * This spell with everything another one has, whose ring is smaller. Its marks count for less, by how much smaller it is, so
	 * that a tiny ring can't add as much as a big one.
	 */
	Inkwork with(Inkwork other, float radius) {
		float smaller = other.ring.radius() / this.ring.radius();
		return new Inkwork(this.ring, both(this.others, other.rings()), radius, both(this.hearts, other.hearts),
			both(this.marks, other.marks.stream().map(mark -> mark.scaled(smaller)).toList()), both(this.blots, other.blots));
	}

	private static <T> List<T> both(List<T> ours, List<T> theirs) {
		return Stream.concat(ours.stream(), theirs.stream()).toList();
	}

	/** There's something in the ring, but no heart that can be made out. An empty ring is a spell of its own, and this isn't one. */
	public boolean unreadable() {
		return this.hearts.isEmpty() && !this.blots.isEmpty();
	}

	/** From 0 to 1. The rings count for as much as all the symbols together, and every blot as an unreadable symbol. */
	public float neatness() {
		float roundness = (float) this.rings().stream().mapToDouble(Ring::roundness).average().orElseThrow();
		int signs = this.hearts.size() + this.marks.size() + this.blots.size();
		if (signs == 0) {
			return roundness;
		}
		double clarity = this.hearts.stream().mapToDouble(Sign::clarity).sum() + this.marks.stream().mapToDouble(Sign::clarity).sum();
		return (float) (roundness + clarity / signs) / 2;
	}
}
