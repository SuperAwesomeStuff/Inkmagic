package com.superawesomestuff.inkmagic.reading;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Turns strokes into an {@link Inkwork}. */
public final class InkworkReader {
	/** Change this with any change to what a drawing means, so that drawings made before it can keep theirs. */
	public static final int VERSION = 1;
	/** A symbol centred closer to the middle than this, in ring radii, is a heart. */
	private static final float HEART_REACH = 0.4F;
	/** No symbol has more strokes. A few spare ones allow for a shaky pen. */
	private static final int MOST_STROKES = 8;
	/** Strokes further apart than this, in ring radii, are never one symbol. */
	private static final float APART = 0.35F;

	/** Strokes this close were most likely meant as one symbol, so two symbols have to explain this much more ink. */
	private static final float TOGETHER = 1.6F;

	/** One way to divide some strokes into symbols, and how much more of their ink it explains than it leaves as blots. */
	private record Division(List<Inkwork.Sign> signs, List<Dot> blots, float explained) {
		Division and(Division other) {
			List<Inkwork.Sign> signs = new ArrayList<>(this.signs);
			signs.addAll(other.signs);
			List<Dot> blots = new ArrayList<>(this.blots);
			blots.addAll(other.blots);
			return new Division(signs, blots, this.explained + other.explained);
		}
	}

	private record Group(List<Stroke> strokes, Division division) {
	}

	private InkworkReader() {
	}

	public static Optional<Inkwork> read(List<Stroke> strokes) {
		return RingFinder.biggest(strokes).map(found -> {
			List<Stroke> inside = strokes.stream()
				.filter(stroke -> !found.strokes().contains(stroke))
				.filter(stroke -> found.ring().centre().distanceTo(middle(List.of(stroke))) < found.ring().radius())
				.toList();
			List<Inkwork.Sign> hearts = new ArrayList<>(), marks = new ArrayList<>();
			List<Dot> blots = new ArrayList<>();
			for (Group group : divide(inside, found.ring())) {
				for (Inkwork.Sign sign : group.division.signs) {
					(sign.symbol().kind == Symbol.Kind.HEART ? hearts : marks).add(sign);
				}
				blots.addAll(group.division.blots);
			}
			return new Inkwork(found.ring(), List.copyOf(hearts), List.copyOf(marks), List.copyOf(blots));
		});
	}

	/**
	 * Joins the closest groups of strokes first, and at each join keeps whichever explains more ink: one symbol made of both,
	 * or what each was before.
	 */
	private static List<Group> divide(List<Stroke> strokes, Ring ring) {
		List<Group> groups = new ArrayList<>();
		for (Stroke stroke : strokes) {
			List<Stroke> alone = List.of(stroke);
			groups.add(new Group(alone, asOne(alone, ring)));
		}
		while (true) {
			int first = -1, second = -1;
			float closest = APART * ring.radius();
			for (int i = 0; i < groups.size(); i++) {
				for (int j = i + 1; j < groups.size(); j++) {
					if (groups.get(i).strokes.size() + groups.get(j).strokes.size() <= MOST_STROKES) {
						float distance = between(groups.get(i).strokes, groups.get(j).strokes);
						if (distance < closest) {
							closest = distance;
							first = i;
							second = j;
						}
					}
				}
			}
			if (first < 0) {
				return groups;
			}
			Group b = groups.remove(second), a = groups.remove(first);
			List<Stroke> both = new ArrayList<>(a.strokes);
			both.addAll(b.strokes);
			Division together = asOne(both, ring), separate = a.division.and(b.division);
			groups.add(new Group(both, together.explained > 0 && together.explained * TOGETHER >= separate.explained ? together : separate));
		}
	}

	private static Division asOne(List<Stroke> strokes, Ring ring) {
		Dot middle = middle(strokes), at = middle.minus(ring.centre());
		at = new Dot(at.x() / ring.radius(), at.y() / ring.radius());
		float size = size(strokes) / ring.radius(), ink = 0;
		for (Stroke stroke : strokes) {
			ink += stroke.length();
		}
		float out = (float) Math.hypot(at.x(), at.y());
		Symbol.Kind kind = out < HEART_REACH ? Symbol.Kind.HEART : Symbol.Kind.MARK;
		Optional<SymbolReader.Reading> reading = size > 1.4F ? Optional.empty() : SymbolReader.read(kind, strokes);
		if (reading.isEmpty()) {
			return new Division(List.of(), List.of(at), -ink);
		}
		SymbolReader.Reading read = reading.get();
		double facing = read.turn() - Math.PI / 2;
		float outward = kind == Symbol.Kind.HEART ? 0 : (float) (Math.cos(facing) * at.x() + Math.sin(facing) * at.y()) / out;
		Inkwork.Sign sign = new Inkwork.Sign(read.symbol(), at, size, outward, (float) facing, read.clarity());
		return new Division(List.of(sign), List.of(), ink * (0.5F + read.clarity()));
	}

	private static float between(List<Stroke> a, List<Stroke> b) {
		float closest = Float.MAX_VALUE;
		for (Stroke s : a) {
			for (Stroke t : b) {
				closest = Math.min(closest, Math.min(between(s, t), between(t, s)));
			}
		}
		return closest;
	}

	/** From the dots of one to the lines of the other. */
	private static float between(Stroke dots, Stroke lines) {
		float closest = Float.MAX_VALUE;
		for (Dot dot : dots.dots()) {
			closest = Math.min(closest, dot.distanceTo(lines.dots().getFirst()));
			for (int i = 1; i < lines.dots().size(); i++) {
				Dot a = lines.dots().get(i - 1), line = lines.dots().get(i).minus(a), from = dot.minus(a);
				float square = line.x() * line.x() + line.y() * line.y();
				float t = square == 0 ? 0 : Math.clamp((from.x() * line.x() + from.y() * line.y()) / square, 0F, 1F);
				closest = Math.min(closest, from.distanceTo(new Dot(line.x() * t, line.y() * t)));
			}
		}
		return closest;
	}

	private static float[] box(List<Stroke> strokes) {
		float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
		for (Stroke stroke : strokes) {
			for (Dot dot : stroke.dots()) {
				box[0] = Math.min(box[0], dot.x());
				box[1] = Math.min(box[1], dot.y());
				box[2] = Math.max(box[2], dot.x());
				box[3] = Math.max(box[3], dot.y());
			}
		}
		return box;
	}

	private static Dot middle(List<Stroke> strokes) {
		float[] box = box(strokes);
		return new Dot((box[0] + box[2]) / 2, (box[1] + box[3]) / 2);
	}

	private static float size(List<Stroke> strokes) {
		float[] box = box(strokes);
		return Math.max(box[2] - box[0], box[3] - box[1]);
	}
}
