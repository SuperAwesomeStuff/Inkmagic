package com.superawesomestuff.inkmagic.reading;

import java.util.Comparator;
import java.util.List;

/** One line of ink, from pressing the pen down to lifting it. */
public record Stroke(List<Dot> dots) {
	private static final Comparator<Dot> DOTS = Comparator.comparingDouble(Dot::x).thenComparingDouble(Dot::y);
	/** Goes by where the line is, not when it was drawn. */
	static final Comparator<Stroke> ORDER = (a, b) -> {
		for (int i = 0; i < Math.min(a.dots.size(), b.dots.size()); i++) {
			int order = DOTS.compare(a.dots.get(i), b.dots.get(i));
			if (order != 0) {
				return order;
			}
		}
		return Integer.compare(a.dots.size(), b.dots.size());
	};

	public Stroke {
		dots = List.copyOf(dots);
		if (dots.isEmpty()) {
			throw new IllegalArgumentException("A stroke needs at least one dot");
		}
	}

	/** The same line whichever end it was drawn from, so that direction can't change how it's read. */
	Stroke oneWay() {
		Stroke reversed = new Stroke(this.dots.reversed());
		return ORDER.compare(this, reversed) <= 0 ? this : reversed;
	}

	public float length() {
		float length = 0;
		for (int i = 1; i < this.dots.size(); i++) {
			length += this.dots.get(i - 1).distanceTo(this.dots.get(i));
		}
		return length;
	}
}
