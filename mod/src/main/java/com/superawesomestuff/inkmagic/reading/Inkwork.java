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
	private static final float EMPTY_ROUNDNESS = 0.35F, SHORT = 1.2F;

	/**
	 * A symbol where it was drawn.
	 *
	 * @param at from the centre of its own ring, in radii of that ring
	 * @param size its longest side, in radii of the whole spell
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

	/** A ring with no symbol in it has to be rounder than this. Loam starts with a square, which is at 0. */
	boolean isRoughAndEmpty() {
		return this.hearts.isEmpty() && this.marks.isEmpty() && this.ring.roundness() < EMPTY_ROUNDNESS;
	}

	/** Whether a line from outside that ends here is drawn to one of its rings. It may stop just short, or overshoot into the ring. */
	boolean touches(Dot dot) {
		return this.rings().stream().anyMatch(ring -> ring.centre().distanceTo(dot) <= ring.radius() * SHORT);
	}

	public List<Ring> rings() {
		return Stream.concat(Stream.of(this.ring), this.others.stream()).toList();
	}

	/**
	 * This spell with everything another one has, which was drawn inside or joined to it. Its symbols count for less, by how much
	 * smaller its ring is than the whole.
	 */
	Inkwork with(Inkwork other, float radius) {
		return new Inkwork(this.ring, Stream.concat(this.others.stream(), other.rings().stream()).toList(), radius,
			both(this.hearts, this.radius, other.hearts, other.radius, radius), both(this.marks, this.radius, other.marks, other.radius, radius),
			Stream.concat(this.blots.stream(), other.blots.stream()).toList());
	}

	private static List<Sign> both(List<Sign> ours, float ourRadius, List<Sign> theirs, float theirRadius, float radius) {
		return Stream.concat(ours.stream().map(sign -> sign.scaled(ourRadius / radius)), theirs.stream().map(sign -> sign.scaled(theirRadius / radius))).toList();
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
