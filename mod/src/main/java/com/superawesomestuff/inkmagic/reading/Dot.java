package com.superawesomestuff.inkmagic.reading;

/** A point of ink. Y grows downwards, as on a screen. */
public record Dot(float x, float y) {
	/** Far beyond any drawing, and small enough that sums of squares stay exact enough to use. */
	private static final float FURTHEST = 100_000;

	public Dot {
		if (!(Math.abs(x) <= FURTHEST && Math.abs(y) <= FURTHEST)) {
			throw new IllegalArgumentException("A dot can't be at " + x + ", " + y);
		}
	}

	public float distanceTo(Dot other) {
		float dx = this.x - other.x, dy = this.y - other.y;
		return (float) Math.sqrt(dx * dx + dy * dy);
	}

	/** Turned clockwise as seen on the page. */
	Dot turned(double radians) {
		double cos = Math.cos(radians), sin = Math.sin(radians);
		return new Dot((float) (this.x * cos - this.y * sin), (float) (this.x * sin + this.y * cos));
	}

	Dot minus(Dot other) {
		return new Dot(this.x - other.x, this.y - other.y);
	}
}
