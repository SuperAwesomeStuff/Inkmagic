package com.superawesomestuff.inkmagic.reading;

import java.util.List;

/** One line of ink, from pressing the pen down to lifting it. */
public record Stroke(List<Dot> dots) {
	public Stroke {
		dots = List.copyOf(dots);
		if (dots.isEmpty()) {
			throw new IllegalArgumentException("A stroke needs at least one dot");
		}
	}

	float length() {
		float length = 0;
		for (int i = 1; i < this.dots.size(); i++) {
			length += this.dots.get(i - 1).distanceTo(this.dots.get(i));
		}
		return length;
	}
}
