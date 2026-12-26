package com.superawesomestuff.inkmagic.reading;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
	/** A ring with no symbol in it has to be this round. Loam starts with a square, which is at 0. */
	private static final float EMPTY_ROUNDNESS = 0.35F;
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

	private InkworkReader() {
	}

	/** Takes about 30 ms for a full drawing and 500 ms for the worst one allowed, so don't call it on the server's main thread. */
	public static List<Inkwork> read(List<Stroke> drawing) {
		if (drawing.size() > MOST_STROKES_READ || drawing.stream().mapToInt(stroke -> stroke.dots().size()).sum() > MOST_DOTS_READ
			|| !drawing.stream().flatMap(stroke -> stroke.dots().stream()).allMatch(dot -> Math.abs(dot.x()) <= FURTHEST && Math.abs(dot.y()) <= FURTHEST)) {
			return List.of();
		}
		List<Stroke> strokes = drawing.stream().map(Stroke::oneWay).sorted(Stroke.ORDER).toList();
		List<Inkwork> inkworks = new ArrayList<>();
		while (inkworks.size() < MOST_RINGS) {
			Optional<RingFinder.Found> biggest = RingFinder.biggest(strokes);
			if (biggest.isEmpty()) {
				break;
			}
			RingFinder.Found found = biggest.get();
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
			if (!hearts.isEmpty() || !marks.isEmpty() || found.ring().roundness() >= EMPTY_ROUNDNESS) {
				inkworks.add(new Inkwork(found.ring(), List.copyOf(hearts), List.copyOf(marks), List.copyOf(blots)));
			}
			strokes = strokes.stream().filter(stroke -> !found.strokes().contains(stroke) && !inside.contains(stroke)).toList();
		}
		return List.copyOf(inkworks);
	}

	/**
	 * Joins the closest groups of strokes first, and at each join keeps whichever explains more ink: one symbol made of both,
	 * or what each was before.
	 */
	private static List<Group> divide(List<Stroke> strokes, Ring ring) {
		int count = strokes.size();
		Group[] groups = new Group[count];
		float[][] apart = new float[count][count];
		for (int i = 0; i < count; i++) {
			List<Stroke> alone = List.of(strokes.get(i));
			groups[i] = new Group(alone, asOne(alone, ring));
			for (int j = 0; j < i; j++) {
				apart[i][j] = apart[j][i] = Math.min(between(strokes.get(i), strokes.get(j)), between(strokes.get(j), strokes.get(i)));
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
