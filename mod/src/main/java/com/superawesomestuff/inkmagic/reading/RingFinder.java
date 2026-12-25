package com.superawesomestuff.inkmagic.reading;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Finds the biggest ring in a drawing, in however many strokes it was drawn. */
final class RingFinder {
	private static final int DIRECTIONS = 360;
	/** How far a ring's line may stray from the circle, as a part of the radius. */
	private static final float STRAY = 0.2F;
	/** The average stray at which roundness reaches 0. A square is at 0.1. */
	private static final float ROUGHEST = 0.09F;
	/** Less of a circle than this is only a curve. */
	private static final float LEAST = 0.6F;

	record Found(Ring ring, List<Stroke> strokes) {
	}

	private record Circle(Dot centre, float radius) {
		boolean near(Stroke stroke) {
			return stroke.dots().stream().allMatch(dot -> Math.abs(this.centre.distanceTo(dot) - this.radius) <= STRAY * this.radius);
		}
	}

	private RingFinder() {
	}

	static Optional<Found> biggest(List<Stroke> strokes) {
		return strokes.stream()
			.flatMap(seed -> around(seed, strokes).stream())
			.max(Comparator.comparingDouble(found -> found.ring.radius()));
	}

	/** Grows a ring from one stroke by adding every stroke that lies along the same circle. */
	private static Optional<Found> around(Stroke seed, List<Stroke> strokes) {
		List<Stroke> ring = List.of(seed);
		Circle circle = null;
		for (int i = 0; i < 4; i++) {
			circle = fit(ring);
			if (circle == null) {
				return Optional.empty();
			}
			List<Stroke> along = strokes.stream().filter(circle::near).toList();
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
		if (determinant < 1e-6 * (uu + vv) * (uu + vv)) {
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
