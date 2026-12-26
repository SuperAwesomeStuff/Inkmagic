package com.superawesomestuff.inkmagic.reading;

import java.util.List;

/**
 * What a drawing says.
 *
 * @param blots groups of strokes inside the ring that aren't clearly any symbol
 */
public record Inkwork(Ring ring, List<Sign> hearts, List<Sign> marks, List<Dot> blots) {
	/**
	 * A symbol where it was drawn.
	 *
	 * @param at from the centre, in ring radii
	 * @param size its longest side, in ring radii
	 * @param outward for a mark, 1 points straight out of the ring, -1 straight at the heart and 0 sideways
	 * @param facing the direction a mark points on the drawing, in radians
	 */
	public record Sign(Symbol symbol, Dot at, float size, float outward, float facing, float clarity) {
		public boolean reversed() {
			return this.outward < -0.5F;
		}
	}

	/** There's something in the ring, but no heart that can be made out. An empty ring is a spell of its own, and this isn't one. */
	public boolean unreadable() {
		return this.hearts.isEmpty() && !this.blots.isEmpty();
	}

	/** From 0 to 1. The ring counts for as much as all the symbols together, and every blot as an unreadable symbol. */
	public float neatness() {
		int signs = this.hearts.size() + this.marks.size() + this.blots.size();
		if (signs == 0) {
			return this.ring.roundness();
		}
		double clarity = this.hearts.stream().mapToDouble(Sign::clarity).sum() + this.marks.stream().mapToDouble(Sign::clarity).sum();
		return (float) (this.ring.roundness() + clarity / signs) / 2;
	}
}
