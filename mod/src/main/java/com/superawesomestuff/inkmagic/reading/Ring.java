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

	public boolean closed() {
		return this.gap <= SLIP;
	}
}
