package com.superawesomestuff.inkmagic.reading;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Turns strokes into {@link Inkwork}s, the biggest first. */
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

	/**
	 * More than this isn't read at all. A full drawing with a heart and eight marks has about 25 strokes, and the time to read
	 * one grows with their number.
	 */
	public static final int MOST_STROKES_READ = 64, MOST_DOTS_READ = 6000;
	/** Rings that don't touch are spells of their own. More than this many, and the smallest ones aren't read. */
	private static final int MOST_RINGS = 4;
	/** After this many circles that weren't rings, no more are tried. A page of circles would take seconds otherwise. */
	private static final int MOST_FAILURES = 12;
	/** A smaller ring than this inside another, in radii of the outer one, is part of a symbol. */
	private static final float LEAST_INNER = 0.25F;
	/** Dots further out than this, or that aren't numbers, come from a broken or hostile client. */
	private static final float FURTHEST = 100_000;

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

	/** A spell and the strokes it's made of. */
	private record Part(Inkwork inkwork, List<Stroke> strokes) {
	}

	private record Pair(Stroke a, Stroke b) {
	}

	/** Rings in rings are read from the inside out, and one that turns out to be none has its strokes read again. */
	private record Question(Symbol.Kind kind, List<Stroke> strokes) {
	}

	private final Map<Question, Optional<SymbolReader.Reading>> readings = new HashMap<>();
	private final Map<Pair, Float> apart = new HashMap<>();
	/** Circles with no symbol in them, which aren't worth a second look from another ring around them. */
	private final List<Stroke> empty = new ArrayList<>();
	private int failures;

	private InkworkReader() {
	}

	/** Takes about 30 ms for a full drawing and about 600 ms for the worst one allowed, so don't call it on the server's main thread. */
	public static List<Inkwork> read(List<Stroke> drawing) {
		if (drawing.size() > MOST_STROKES_READ || drawing.stream().mapToInt(stroke -> stroke.dots().size()).sum() > MOST_DOTS_READ
			|| !drawing.stream().flatMap(stroke -> stroke.dots().stream()).allMatch(dot -> Math.abs(dot.x()) <= FURTHEST && Math.abs(dot.y()) <= FURTHEST)) {
			return List.of();
		}
		List<Stroke> strokes = drawing.stream().map(Stroke::oneWay).sorted(Stroke.ORDER).toList();
		return new InkworkReader().readAll(strokes);
	}

	private List<Inkwork> readAll(List<Stroke> strokes) {
		List<RingFinder.Found> rings = new ArrayList<>();
		List<Stroke> left = strokes;
		while (rings.size() < MOST_RINGS) {
			Optional<RingFinder.Found> found = RingFinder.biggest(left);
			if (found.isEmpty()) {
				break;
			}
			rings.add(found.get());
			left = without(without(left, found.get().strokes()), within(found.get().ring(), left));
		}
		List<Stroke> loose = strokes;
		for (RingFinder.Found ring : rings) {
			loose = without(loose, ring.strokes());
		}
		// Lines between rings come first, because one that runs far into a ring would look like something drawn in it.
		List<Stroke> lines = loose.stream().filter(stroke -> rings.stream().anyMatch(a -> rings.stream().anyMatch(b -> a.ring().isJoinedTo(b.ring(), stroke)))).toList();
		left = without(strokes, lines);
		List<Inkwork> inkworks = new ArrayList<>();
		for (RingFinder.Found ring : rings) {
			Part part = this.inside(ring, left, 1);
			if (!part.inkwork.isRoughAndEmpty()) {
				inkworks.add(part.inkwork);
			}
			left = without(left, part.strokes);
		}
		return joined(inkworks, lines);
	}

	private static List<Stroke> within(Ring ring, List<Stroke> strokes) {
		return strokes.stream().filter(stroke -> ring.centre().distanceTo(middle(List.of(stroke))) < ring.radius()).toList();
	}

	/** Everything a ring holds, with any rings in it. */
	private Part inside(RingFinder.Found found, List<Stroke> strokes, int depth) {
		Ring ring = found.ring();
		List<Stroke> inside = within(ring, without(strokes, found.strokes()));
		List<Stroke> used = new ArrayList<>(found.strokes());
		used.addAll(inside);
		List<Inkwork> inner = new ArrayList<>();
		// What may still hold a ring. The strokes of one that turns out to be a symbol are only read as that.
		List<Stroke> left = without(inside, this.empty);
		while (depth < MOST_RINGS && inner.size() < MOST_RINGS && this.failures < MOST_FAILURES) {
			Optional<RingFinder.Found> next = RingFinder.biggest(left);
			if (next.isEmpty() || next.get().ring().radius() < LEAST_INNER * ring.radius()) {
				break;
			}
			Part part = next.get().ring().isRound() ? this.inside(next.get(), left, depth + 1) : null;
			if (part == null || part.inkwork.isEmpty()) {
				this.failures++;
				this.empty.addAll(next.get().strokes());
				left = without(left, this.empty);
			} else {
				inner.add(part.inkwork);
				left = without(left, part.strokes);
				inside = without(inside, part.strokes);
			}
		}
		List<Inkwork.Sign> hearts = new ArrayList<>(), marks = new ArrayList<>();
		List<Dot> blots = new ArrayList<>();
		for (Group group : this.divide(inside, ring)) {
			for (Inkwork.Sign sign : group.division.signs) {
				(sign.symbol().kind == Symbol.Kind.HEART ? hearts : marks).add(sign);
			}
			blots.addAll(group.division.blots);
		}
		Inkwork inkwork = new Inkwork(ring, List.of(), ring.radius(), List.copyOf(hearts), List.copyOf(marks), List.copyOf(blots));
		for (Inkwork part : inner) {
			inkwork = inkwork.with(part, ring.radius());
		}
		return new Part(inkwork, used);
	}

	/** Rings with a line between them are one spell, as strong as one ring with the area of both. */
	private static List<Inkwork> joined(List<Inkwork> inkworks, List<Stroke> lines) {
		List<Inkwork> left = new ArrayList<>(inkworks);
		for (Stroke line : lines) {
			Inkwork from = null, to = null;
			float nearest = Float.POSITIVE_INFINITY;
			// Rings can be so close that both ends are near both of them, so the pair that fits best is the one that was meant.
			for (Inkwork a : left) {
				for (Inkwork b : left) {
					float off = a == b ? Float.POSITIVE_INFINITY : a.distanceTo(line.dots().getFirst()) + b.distanceTo(line.dots().getLast());
					if (off < nearest) {
						nearest = off;
						from = a;
						to = b;
					}
				}
			}
			if (from != null) {
				Inkwork bigger = from.ring().radius() >= to.ring().radius() ? from : to, smaller = bigger == from ? to : from;
				left.set(left.indexOf(bigger), bigger.with(smaller, (float) Math.hypot(bigger.radius(), smaller.radius())));
				left.remove(smaller);
			}
		}
		return List.copyOf(left);
	}

	private static List<Stroke> without(List<Stroke> strokes, List<Stroke> taken) {
		return strokes.stream().filter(stroke -> !taken.contains(stroke)).toList();
	}

	/**
	 * Joins the closest groups of strokes first, and at each join keeps whichever explains more ink: one symbol made of both,
	 * or what each was before.
	 */
	private List<Group> divide(List<Stroke> strokes, Ring ring) {
		int count = strokes.size();
		Group[] groups = new Group[count];
		float[][] apart = new float[count][count];
		for (int i = 0; i < count; i++) {
			List<Stroke> alone = List.of(strokes.get(i));
			groups[i] = new Group(alone, asOne(alone, ring));
			for (int j = 0; j < i; j++) {
				apart[i][j] = apart[j][i] = this.apart.computeIfAbsent(new Pair(strokes.get(i), strokes.get(j)), pair -> Math.min(between(pair.a, pair.b), between(pair.b, pair.a)));
			}
		}
		while (true) {
			int first = -1, second = -1;
			float closest = APART * ring.radius();
			for (int i = 0; i < count; i++) {
				for (int j = i + 1; j < count; j++) {
					if (groups[i] != null && groups[j] != null && apart[i][j] < closest
						&& groups[i].strokes.size() + groups[j].strokes.size() <= MOST_STROKES) {
						closest = apart[i][j];
						first = i;
						second = j;
					}
				}
			}
			if (first < 0) {
				return Arrays.stream(groups).filter(Objects::nonNull).toList();
			}
			Group a = groups[first], b = groups[second];
			List<Stroke> both = new ArrayList<>(a.strokes);
			both.addAll(b.strokes);
			both.sort(Stroke.ORDER);
			Division together = asOne(both, ring), separate = a.division.and(b.division);
			groups[first] = new Group(both, together.explained > 0 && together.explained * TOGETHER >= separate.explained ? together : separate);
			groups[second] = null;
			for (int i = 0; i < count; i++) {
				apart[first][i] = apart[i][first] = Math.min(apart[first][i], apart[second][i]);
			}
		}
	}

	private Division asOne(List<Stroke> strokes, Ring ring) {
		Dot middle = middle(strokes), at = middle.minus(ring.centre());
		at = new Dot(at.x() / ring.radius(), at.y() / ring.radius());
		float size = size(strokes) / ring.radius(), ink = 0;
		for (Stroke stroke : strokes) {
			ink += stroke.length();
		}
		float out = (float) Math.hypot(at.x(), at.y());
		Symbol.Kind kind = out < HEART_REACH ? Symbol.Kind.HEART : Symbol.Kind.MARK;
		Optional<SymbolReader.Reading> reading = size > 1.4F ? Optional.empty() : this.readings.computeIfAbsent(new Question(kind, strokes), asked -> SymbolReader.read(asked.kind, asked.strokes));
		if (reading.isEmpty()) {
			return new Division(List.of(), List.of(at), -ink);
		}
		SymbolReader.Reading read = reading.get();
		double facing = read.turn() - Math.PI / 2;
		float outward = kind == Symbol.Kind.HEART ? 0 : (float) (Math.cos(facing) * at.x() + Math.sin(facing) * at.y()) / out;
		Inkwork.Sign sign = new Inkwork.Sign(read.symbol(), at, size, outward, (float) facing, read.clarity());
		return new Division(List.of(sign), List.of(), ink * (0.5F + read.clarity()));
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
