package com.superawesomestuff.inkmagic.reading;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Finds the biggest ring in a drawing, in however many strokes it was drawn. */
final class RingFinder {
	private static final int DIRECTIONS = 360;
	/** How far a ring's line may stray from the circle at any point and on average, as a part of the radius. */
	private static final float STRAY = 0.2F, USUAL_STRAY = 0.1F;
	/** How much of a stroke may stray further, for a hand that overshoots at the end. */
	private static final float OVERSHOOT = 0.1F;
	/** How much a stroke may move in or out for its length and still run along the circle. */
	private static final float SLANT = 0.35F;
	/** A stroke shorter than this, in radians, is part of the ring only if both its ends touch other parts. Marks near the ring don't. */
	private static final float SHORT = 0.7F;
	private static final float TOUCHING = 0.1F;
	/** A line this many times as long as the circle is shading, not a ring. It would also take long to follow. */
	private static final float MOST_LAPS = 3;
	/** The average stray at which roundness reaches 0. A square is at 0.1. */
	private static final float ROUGHEST = 0.09F;
	/** Less of a circle than this is only a curve. */
	private static final float LEAST = 0.6F;

	record Found(Ring ring, List<Stroke> strokes) {
	}

	private record Circle(Dot centre, float radius) {
		float stray(Dot dot) {
			return Math.abs(this.centre.distanceTo(dot) / this.radius - 1);
		}

		boolean follows(Stroke stroke) {
			if (stroke.length() > MOST_LAPS * Math.TAU * this.radius) {
				return false;
			}
			List<Dot> line = walk(stroke, this.radius / 50);
			double stray = 0;
			float nearest = Float.MAX_VALUE, furthest = 0;
			int kept = 0;
			for (Dot dot : line) {
				if (this.stray(dot) <= STRAY) {
					kept++;
					stray += this.stray(dot);
					nearest = Math.min(nearest, this.centre.distanceTo(dot));
					furthest = Math.max(furthest, this.centre.distanceTo(dot));
				}
			}
			return kept >= (1 - OVERSHOOT) * line.size() && stray <= USUAL_STRAY * kept && furthest - nearest <= SLANT * stroke.length();
		}

		boolean isLong(Stroke stroke) {
			return stroke.length() >= SHORT * this.radius;
		}

		/** Drops loose short strokes, then any that were only touching those, until every stroke left is part of a chain. */
		List<Stroke> chained(List<Stroke> following) {
			int count = following.size();
			List<List<Dot>> lines = following.stream().map(stroke -> walk(stroke, this.radius / 50)).toList();
			// For each stroke, the others that its first and last dot touch.
			BitSet[] first = new BitSet[count], last = new BitSet[count];
			for (int i = 0; i < count; i++) {
				first[i] = this.touching(following.get(i).dots().getFirst(), i, lines);
				last[i] = this.touching(following.get(i).dots().getLast(), i, lines);
			}
			BitSet chain = new BitSet(count);
			chain.set(0, count);
			for (boolean changed = true; changed; ) {
				changed = false;
				for (int i = chain.nextSetBit(0); i >= 0; i = chain.nextSetBit(i + 1)) {
					if (!this.isLong(following.get(i)) && !(first[i].intersects(chain) && last[i].intersects(chain))) {
						chain.clear(i);
						changed = true;
					}
				}
			}
			return chain.stream().mapToObj(following::get).toList();
		}

		private BitSet touching(Dot end, int self, List<List<Dot>> lines) {
			BitSet touching = new BitSet(lines.size());
			for (int i = 0; i < lines.size(); i++) {
				touching.set(i, i != self && lines.get(i).stream().anyMatch(dot -> dot.distanceTo(end) <= TOUCHING * this.radius));
			}
			return touching;
		}
	}

	private RingFinder() {
	}

	static Optional<Found> biggest(List<Stroke> strokes) {
		float longest = (float) strokes.stream().mapToDouble(Stroke::length).max().orElse(0);
		return Stream.concat(
				strokes.stream().filter(seed -> seed.length() >= longest / 4).map(List::of),
				Stream.of(outermost(strokes)).filter(seed -> !seed.isEmpty()))
			.flatMap(seed -> around(seed, strokes).stream())
			.max(Comparator.comparingDouble(found -> found.ring.radius()));
	}

	/** The strokes at the edge of the drawing. A ring in many short pieces is easier to see from these than from any one of them. */
	private static List<Stroke> outermost(List<Stroke> strokes) {
		float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
		for (Stroke stroke : strokes) {
			for (Dot dot : stroke.dots()) {
				left = Math.min(left, dot.x());
				right = Math.max(right, dot.x());
				top = Math.min(top, dot.y());
				bottom = Math.max(bottom, dot.y());
			}
		}
		Circle edge = new Circle(new Dot((left + right) / 2, (top + bottom) / 2), Math.max(right - left, bottom - top) / 2);
		return strokes.stream().filter(stroke -> stroke.dots().stream().allMatch(dot -> edge.stray(dot) <= STRAY)).toList();
	}

	/** Grows a ring from some strokes by adding every stroke that lies along the same circle. */
	private static Optional<Found> around(List<Stroke> seed, List<Stroke> strokes) {
		List<Stroke> ring = seed;
		Circle circle = null;
		for (int i = 0; i < 4; i++) {
			circle = fit(ring);
			if (circle == null) {
				return Optional.empty();
			}
			List<Stroke> along = circle.chained(strokes.stream().filter(circle::follows).toList());
			if (along.isEmpty()) {
				return Optional.empty();
			}
			if (along.equals(ring)) {
				break;
			}
			ring = along;
		}
		return measure(circle, ring);
	}

	private static Optional<Found> measure(Circle circle, List<Stroke> ring) {
		boolean[] inked = new boolean[DIRECTIONS];
		double stray = 0;
		int dots = 0;
		for (Stroke stroke : ring) {
			for (Dot dot : walk(stroke, circle.radius / 100)) {
				if (circle.stray(dot) > STRAY) {
					continue;
				}
				Dot from = dot.minus(circle.centre);
				double angle = Math.atan2(from.y(), from.x());
				inked[Math.floorMod((int) Math.floor(angle / Math.TAU * DIRECTIONS), DIRECTIONS)] = true;
				double off = circle.centre.distanceTo(dot) / circle.radius - 1;
				stray += off * off;
				dots++;
			}
		}
		int covered = 0, widest = 0, widestEnd = 0, run = 0;
		for (int i = 0; i < DIRECTIONS * 2; i++) {
			boolean ink = inked[i % DIRECTIONS];
			covered += ink && i < DIRECTIONS ? 1 : 0;
			run = ink ? 0 : run + 1;
			if (run > widest) {
				widest = run;
				widestEnd = i;
			}
		}
		if (covered < LEAST * DIRECTIONS) {
			return Optional.empty();
		}
		float roundness = (float) Math.clamp(1 - Math.sqrt(stray / dots) / ROUGHEST, 0, 1);
		float turn = (float) Math.TAU / DIRECTIONS;
		return Optional.of(new Found(new Ring(circle.centre, circle.radius, roundness, widest * turn, (widestEnd + 1 - widest / 2F) * turn % (float) Math.TAU), ring));
	}

	/** Least squares (Kasa). It's exact enough here, because less than {@link #LEAST} of a circle isn't accepted. */
	private static Circle fit(List<Stroke> strokes) {
		List<Dot> dots = new ArrayList<>();
		float length = 0;
		for (Stroke stroke : strokes) {
			length += stroke.length();
		}
		for (Stroke stroke : strokes) {
			dots.addAll(walk(stroke, length / 200));
		}
		double mx = dots.stream().mapToDouble(Dot::x).average().orElseThrow(), my = dots.stream().mapToDouble(Dot::y).average().orElseThrow();
		double uu = 0, vv = 0, uv = 0, uz = 0, vz = 0, z = 0;
		for (Dot dot : dots) {
			double u = dot.x() - mx, v = dot.y() - my, square = u * u + v * v;
			uu += u * u;
			vv += v * v;
			uv += u * v;
			uz += u * square;
			vz += v * square;
			z += square;
		}
		double determinant = uu * vv - uv * uv;
		// Dots in one place or along a straight line.
		if (determinant <= 1e-6 * (uu + vv) * (uu + vv)) {
			return null;
		}
		double u = (uz * vv - vz * uv) / (2 * determinant), v = (vz * uu - uz * uv) / (2 * determinant);
		return new Circle(new Dot((float) (u + mx), (float) (v + my)), (float) Math.sqrt(u * u + v * v + z / dots.size()));
	}

	/** The stroke's dots with the spaces between them filled in, because a fast hand leaves them far apart. */
	private static List<Dot> walk(Stroke stroke, float step) {
		List<Dot> walked = new ArrayList<>();
		walked.add(stroke.dots().getFirst());
		for (int i = 1; i < stroke.dots().size(); i++) {
			Dot a = stroke.dots().get(i - 1), b = stroke.dots().get(i);
			int steps = step <= 0 ? 1 : (int) Math.clamp(Math.ceil(a.distanceTo(b) / step), 1, 2000);
			for (int s = 1; s <= steps; s++) {
				float t = (float) s / steps;
				walked.add(new Dot(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t));
			}
		}
		return walked;
	}
}
