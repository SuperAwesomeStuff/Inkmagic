package com.superawesomestuff.inkmagic.reading;

import java.util.ArrayList;
import java.util.List;

/**
 * A symbol as evenly spaced points, whatever order it was drawn in. Compared as in the $P recogniser (Vatavu, Anthony and
 * Wobbrock, 2012).
 */
final class Cloud {
	private final Dot[] dots;

	private Cloud(Dot[] dots) {
		this.dots = dots;
	}

	/** Centred and scaled to a box of 1, keeping its proportions. */
	static Cloud of(List<Stroke> strokes, double turn, int size) {
		List<Dot> even = spread(strokes, size);
		float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE, x = 0, y = 0;
		for (int i = 0; i < size; i++) {
			Dot dot = even.get(i).turned(turn);
			even.set(i, dot);
			left = Math.min(left, dot.x());
			right = Math.max(right, dot.x());
			top = Math.min(top, dot.y());
			bottom = Math.max(bottom, dot.y());
			x += dot.x() / size;
			y += dot.y() / size;
		}
		float scale = Math.max(1e-6F, (float) Math.hypot(right - left, bottom - top));
		Dot[] dots = new Dot[size];
		for (int i = 0; i < size; i++) {
			dots[i] = new Dot((even.get(i).x() - x) / scale, (even.get(i).y() - y) / scale);
		}
		return new Cloud(dots);
	}

	private static List<Dot> spread(List<Stroke> strokes, int size) {
		float total = 0;
		for (Stroke stroke : strokes) {
			total += stroke.length();
		}
		List<Dot> even = new ArrayList<>(size);
		float step = total / size, next = step / 2, walked = 0;
		for (Stroke stroke : strokes) {
			for (int i = 1; i < stroke.dots().size(); i++) {
				Dot a = stroke.dots().get(i - 1), b = stroke.dots().get(i);
				float length = a.distanceTo(b);
				while (length > 0 && next <= walked + length && even.size() < size) {
					float t = (next - walked) / length;
					even.add(new Dot(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t));
					next += step;
				}
				walked += length;
			}
		}
		Dot last = strokes.getLast().dots().getLast();
		while (even.size() < size) {
			even.add(last);
		}
		return even;
	}

	/** The average distance between matched points: 0 is identical. */
	float distanceTo(Cloud other) {
		float best = Float.MAX_VALUE;
		int size = this.dots.length, step = (int) Math.sqrt(size);
		for (int start = 0; start < size; start += step) {
			best = Math.min(best, Math.min(match(this.dots, other.dots, start, best), match(other.dots, this.dots, start, best)));
		}
		return best;
	}

	/** Early points choose from every partner and late ones get what's left, so early ones count for more. */
	private static float match(Dot[] from, Dot[] to, int start, float giveUp) {
		int size = from.length;
		boolean[] taken = new boolean[size];
		float sum = 0, weights = size * (size + 1) / 2F;
		for (int n = 0; n < size; n++) {
			Dot dot = from[(start + n) % size];
			int nearest = -1;
			float distance = Float.MAX_VALUE;
			for (int j = 0; j < size; j++) {
				if (!taken[j]) {
					float d = dot.distanceTo(to[j]);
					if (d < distance) {
						distance = d;
						nearest = j;
					}
				}
			}
			taken[nearest] = true;
			sum += distance * (size - n) / weights;
			if (sum >= giveUp) {
				return sum;
			}
		}
		return sum;
	}
}
