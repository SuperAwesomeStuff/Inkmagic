import com.superawesomestuff.inkmagic.reading.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/** Draws every symbol badly, thousands of times, and counts what the reader makes of it. Run with tools/reading/accuracy.sh. */
class Accuracy {
	static final int DRAWINGS = 400;

	/** With "drawings", measures only whole drawings. */
	public static void main(String[] args) {
		if (args.length > 0 && args[0].equals("drawings")) {
			drawings();
			return;
		}
		time();
		load();
		loadRing();
		loadNested();
		loadCircles();
		plain();
		alone();
		parts();
		for (double wobble : new double[] {0.5, 1.0, 1.6}) {
			Map<String, Integer> outcomes = new ConcurrentHashMap<>();
			IntStream.range(0, Symbol.values().length * DRAWINGS).parallel().forEach(i ->
				outcomes.merge(outcome(Symbol.values()[i / DRAWINGS], wobble, new Random(i * 31L + 7)), 1, Integer::sum));
			int all = Symbol.values().length * DRAWINGS, right = outcomes.getOrDefault("right", 0);
			int blots = outcomes.entrySet().stream().filter(e -> e.getKey().endsWith("blot")).mapToInt(Map.Entry::getValue).sum();
			System.out.printf("wobble %.1f: right %.1f%%, blot %.1f%%, misread %.2f%%%n", wobble, 100.0 * right / all, 100.0 * blots / all,
				100.0 * (all - right - blots) / all);
			outcomes.entrySet().stream().filter(e -> !e.getKey().equals("right")).sorted((x, y) -> y.getValue() - x.getValue()).limit(8)
				.forEach(e -> System.out.println("    " + e));
		}
		drawings();
		twoRings();
		apart();
		Random random = new Random(11);
		int read = 0, forbidden = 0, scribbles = 4000;
		for (int i = 0; i < scribbles; i++) {
			var sign = SymbolReader.read(i % 2 == 0 ? Symbol.Kind.HEART : Symbol.Kind.MARK, scribble(random));
			read += sign.isPresent() ? 1 : 0;
			forbidden += sign.isPresent() && sign.get().symbol().forbidden ? 1 : 0;
		}
		System.out.printf("scribbles taken for a symbol: %.1f%%, for a forbidden one: %d of %d%n", 100.0 * read / scribbles, forbidden, scribbles);
	}

	/** Whole drawings: a wobbly ring, open or closed, with a heart and up to eight marks, some of them reversed. */
	static void drawings() {
		for (double wobble : new double[] {0.5, 1.0}) {
			Map<String, Integer> outcomes = new ConcurrentHashMap<>();
			IntStream.range(0, 1200).parallel().forEach(i -> outcomes.merge(drawing(wobble, new Random(i * 13L + 1)), 1, Integer::sum));
			System.out.printf("whole drawings, wobble %.1f: all right %.1f%%%n", wobble, outcomes.getOrDefault("all right", 0) / 12.0);
			outcomes.entrySet().stream().filter(e -> !e.getKey().equals("all right")).sorted((x, y) -> y.getValue() - x.getValue()).limit(12)
				.forEach(e -> System.out.println("    " + e));
		}
	}

	static String drawing(double wobble, Random random) {
		Symbol[] hearts = Arrays.stream(Symbol.values()).filter(s -> s.kind == Symbol.Kind.HEART).toArray(Symbol[]::new);
		Symbol[] marks = Arrays.stream(Symbol.values()).filter(s -> s.kind == Symbol.Kind.MARK).toArray(Symbol[]::new);
		double radius = 40 + 60 * random.nextDouble(), start = random.nextDouble() * Math.TAU;
		boolean closed = random.nextBoolean();
		double sweep = closed ? Math.TAU * 1.02 : Math.TAU - 0.35 - 0.4 * random.nextDouble(), oval = 1 + 0.04 * wobble * random.nextGaussian();
		List<Stroke> strokes = new ArrayList<>();
		List<Dot> ring = new ArrayList<>();
		circle(ring, 200, 200, radius, oval, start, sweep, wobble, random);
		// In one to six pieces, with a little overlap.
		int pieces = 1 + random.nextInt(6);
		for (int i = 0; i < pieces; i++) {
			strokes.add(new Stroke(ring.subList(60 * i / pieces, Math.min(61, 60 * (i + 1) / pieces + 2))));
		}
		Symbol heart = hearts[random.nextInt(hearts.length)];
		place(strokes, heart, 200, 200, random.nextDouble() * Math.TAU, 0.55 * radius, wobble, random);
		int count = random.nextInt(9);
		double turn = random.nextDouble() * Math.TAU;
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			Symbol mark = marks[random.nextInt(marks.length)];
			boolean reversed = random.nextInt(3) == 0;
			double angle = turn + Math.TAU * i / count;
			double out = 0.64 + 0.16 * random.nextDouble(), size = 0.24 + 0.1 * random.nextDouble();
			place(strokes, mark, 200 + out * radius * Math.cos(angle), 200 + out * radius * Math.sin(angle), angle + Math.PI / 2 + (reversed ? Math.PI : 0),
				size * radius, wobble, random);
			expected.add(mark + (reversed ? "-" : "+"));
		}
		Collections.shuffle(strokes, random);
		var read = InkworkReader.read(strokes);
		if (read.isEmpty()) {
			return "no ring";
		}
		List<Stroke> again = new ArrayList<>(strokes.stream().map(st -> random.nextBoolean() ? new Stroke(st.dots().reversed()) : st).toList());
		Collections.shuffle(again, random);
		if (!InkworkReader.read(again).equals(read)) {
			return "changed by the order of strokes";
		}
		if (read.getFirst().closed() != closed) {
			return closed ? "closed ring read as open" : "open ring read as closed";
		}
		if (read.getFirst().hearts().size() != 1 || read.getFirst().hearts().getFirst().symbol() != heart) {
			return "heart wrong";
		}
		List<String> got = new ArrayList<>(read.getFirst().marks().stream().map(s -> s.symbol() + (s.reversed() ? "-" : "+")).toList());
		Collections.sort(expected);
		Collections.sort(got);
		if (got.equals(expected)) {
			return "all right";
		}
		List<String> extra = new ArrayList<>(got), missing = new ArrayList<>(expected);
		expected.forEach(extra::remove);
		got.forEach(missing::remove);
		return extra.isEmpty() ? "some marks are blots" : "misread " + missing + " as " + extra;
	}

	static void circle(List<Dot> ring, double x, double y, double radius, double oval, double start, double sweep, double wobble, Random random) {
		double drift = 0;
		for (int i = 0; i <= 60; i++) {
			drift = drift * 0.9 + 0.006 * wobble * random.nextGaussian();
			double angle = start + sweep * i / 60;
			ring.add(new Dot((float) (x + radius * oval * (1 + drift) * Math.cos(angle)), (float) (y + radius * (1 + drift) * Math.sin(angle))));
		}
	}

	/** Rings close to each other without a line, which have to stay two spells. */
	static void apart() {
		for (double wobble : new double[] {0.5, 1.0}) {
			long joined = IntStream.range(0, 2000).parallel().filter(i -> {
				Random random = new Random(i * 23L + 9);
				double gap = 3 + 40 * random.nextDouble();
				List<Stroke> strokes = new ArrayList<>();
				for (double x : new double[] {0, 200 + gap}) {
					List<Dot> dots = new ArrayList<>();
					circle(dots, x, 0, 100, 1, random.nextDouble() * 7, Math.TAU * 1.02, wobble, random);
					int pieces = 1 + random.nextInt(4);
					for (int p = 0; p < pieces; p++) {
						strokes.add(new Stroke(dots.subList(60 * p / pieces, Math.min(61, 60 * (p + 1) / pieces + 2))));
					}
					place(strokes, x == 0 ? Symbol.EMBER : Symbol.TIDE, x, 0, random.nextDouble() * 6, 55, wobble, random);
					for (int m = 0; m < 6; m++) {
						double angle = Math.TAU * m / 6;
						place(strokes, Symbol.LANCE, x + 74 * Math.cos(angle), 74 * Math.sin(angle), angle + Math.PI / 2, 30, wobble, random);
					}
				}
				return InkworkReader.read(strokes).stream().anyMatch(inkwork -> inkwork.rings().size() > 1);
			}).count();
			System.out.printf("close rings joined without a line, wobble %.1f: %d of 2000%n", wobble, joined);
		}
	}

	/** Two rings joined by a line, or one inside the other, each with its own symbols. */
	static void twoRings() {
		for (boolean nested : new boolean[] {false, true}) {
			for (double wobble : new double[] {0.5, 1.0}) {
				Map<String, Integer> outcomes = new ConcurrentHashMap<>();
				IntStream.range(0, 1000).parallel().forEach(i -> {
					Random random = new Random(i * 17L + 5);
					double small = nested ? 40 + 15 * random.nextDouble() : 40 + 60 * random.nextDouble(), x = nested ? 200 : 300 + small + 5 + 65 * random.nextDouble();
					List<Stroke> strokes = new ArrayList<>();
					for (double[] ring : new double[][] {{200, 100}, {x, small}}) {
						List<Dot> dots = new ArrayList<>();
						circle(dots, ring[0], 200, ring[1], 1 + 0.04 * wobble * random.nextGaussian(), random.nextDouble() * 6, Math.TAU * 1.02, wobble, random);
						strokes.add(new Stroke(dots));
					}
					place(strokes, Symbol.EMBER, x, 200, random.nextDouble() * 6, 0.55 * small, wobble, random);
					place(strokes, Symbol.LANCE, 200, 200 - 76, 0, 27, wobble, random);
					place(strokes, Symbol.LOFT, 200, 200 + 76, Math.PI, 27, wobble, random);
					if (!nested) {
						place(strokes, Symbol.GALE, 200, 200, random.nextDouble() * 6, 55, wobble, random);
						strokes.add(new Stroke(List.of(new Dot((float) (298 + 5 * wobble * random.nextGaussian()), 200), new Dot((float) (x - small + 5 * wobble * random.nextGaussian()), 204))));
					}
					Collections.shuffle(strokes, random);
					var read = InkworkReader.read(strokes);
					outcomes.merge(read.size() != 1 || read.getFirst().rings().size() != 2 ? "not one spell with two rings"
						: read.getFirst().hearts().size() != (nested ? 1 : 2) || read.getFirst().marks().size() != 2 || !read.getFirst().blots().isEmpty() ? "a symbol wrong" : "all right", 1, Integer::sum);
				});
				System.out.printf("%s rings, wobble %.1f: %s%n", nested ? "nested" : "joined", wobble, new TreeMap<>(outcomes));
			}
		}
	}

	static void place(List<Stroke> strokes, Symbol symbol, double x, double y, double turn, double size, double wobble, Random random) {
		double scale = size / 24;
		for (Stroke stroke : draw(symbol, turn, wobble, random)) {
			strokes.add(new Stroke(stroke.dots().stream().map(d -> new Dot((float) (x + d.x() * scale), (float) (y + d.y() * scale))).toList()));
		}
	}

	/** Alone on one core, after warming up. */
	static void time() {
		Random random = new Random(3);
		long start = 0;
		for (int i = -300; i < 300; i++) {
			if (i == 0) {
				start = System.nanoTime();
			}
			Symbol symbol = Symbol.values()[Math.floorMod(i, Symbol.values().length)];
			SymbolReader.read(symbol.kind, draw(symbol, i, 1, random));
		}
		System.out.printf("one reading takes %.2f ms%n", (System.nanoTime() - start) / 300 / 1e6);
	}

	/** The slowest things a player could send, and a full honest drawing. */
	static void load() {
		Random random = new Random(5);
		for (int[] size : new int[][] {{InkworkReader.MOST_STROKES_READ - 1, 1}, {InkworkReader.MOST_STROKES_READ - 1, 90}, {8, 700}}) {
			List<Stroke> strokes = new ArrayList<>();
			List<Dot> ring = new ArrayList<>();
			for (int i = 0; i <= 100; i++) {
				ring.add(new Dot((float) (100 * Math.cos(Math.TAU * i / 100)), (float) (100 * Math.sin(Math.TAU * i / 100))));
			}
			strokes.add(new Stroke(ring));
			for (int i = 0; i < size[0]; i++) {
				double x = 120 * random.nextDouble() - 60, y = 120 * random.nextDouble() - 60;
				List<Dot> dots = new ArrayList<>();
				for (int d = 0; d < size[1]; d++) {
					dots.add(new Dot((float) (x + 10 * random.nextGaussian()), (float) (y + 10 * random.nextGaussian())));
				}
				strokes.add(new Stroke(dots));
			}
			long start = System.nanoTime();
			for (int i = 0; i < 5; i++) {
				InkworkReader.read(strokes);
			}
			System.out.printf("%d strokes of %d dots take %.0f ms%n", size[0], size[1], (System.nanoTime() - start) / 5e6);
		}
	}

	/** Rings in rings around dense strokes that are nothing. */
	static void loadNested() {
		Random random = new Random(5);
		List<Stroke> strokes = new ArrayList<>();
		for (int radius : new int[] {100, 90, 80, 70}) {
			List<Dot> ring = new ArrayList<>();
			circle(ring, 0, 0, radius, 1, 0, Math.TAU * 1.02, 0, random);
			strokes.add(new Stroke(ring));
		}
		for (int i = 0; i < 60; i++) {
			double x = 80 * random.nextDouble() - 40, y = 80 * random.nextDouble() - 40;
			List<Dot> dots = new ArrayList<>();
			for (int d = 0; d < 90; d++) {
				dots.add(new Dot((float) (x + 8 * random.nextGaussian()), (float) (y + 8 * random.nextGaussian())));
			}
			strokes.add(new Stroke(dots));
		}
		InkworkReader.read(strokes);
		long start = System.nanoTime();
		for (int i = 0; i < 3; i++) {
			InkworkReader.read(strokes);
		}
		System.out.printf("four nested rings around dense strokes take %.0f ms%n", (System.nanoTime() - start) / 3e6);
	}

	/** A page of empty circles, each of which could have been a ring with something in it. */
	static void loadCircles() {
		Random random = new Random(5);
		List<Stroke> strokes = new ArrayList<>();
		for (int i = 0; i < 60; i++) {
			List<Dot> ring = new ArrayList<>();
			double far = i == 0 ? 0 : 40;
			circle(ring, far * (random.nextDouble() - 0.5), far * (random.nextDouble() - 0.5), i == 0 ? 100 : 60 + 36 * random.nextDouble(), 1, random.nextDouble() * 6, Math.TAU * 1.02, 0, random);
			strokes.add(new Stroke(ring));
		}
		InkworkReader.read(strokes);
		long start = System.nanoTime();
		for (int i = 0; i < 3; i++) {
			InkworkReader.read(strokes);
		}
		System.out.printf("60 empty circles in each other take %.0f ms%n", (System.nanoTime() - start) / 3e6);
	}

	/** Short strokes that nearly chain into a ring, beside dense ones: the slowest known drawing for the ring finder. */
	static void loadRing() {
		List<Stroke> strokes = new ArrayList<>();
		for (int i = 0; i < 38; i++) {
			List<Dot> dots = new ArrayList<>();
			for (int d = 0; d <= 10; d++) {
				double angle = 3.72 + 0.122 * i + 0.0176 * d;
				dots.add(new Dot((float) (100 * Math.cos(angle)), (float) (100 * Math.sin(angle))));
			}
			strokes.add(new Stroke(dots));
		}
		for (int i = 0; i < 4; i++) {
			List<Dot> dots = new ArrayList<>();
			for (int d = 0; d < 1395; d++) {
				double angle = 0.59 * i + 0.91 * (d % 2);
				dots.add(new Dot((float) (100 * Math.cos(angle)), (float) (100 * Math.sin(angle))));
			}
			strokes.add(new Stroke(dots));
		}
		InkworkReader.read(strokes);
		long start = System.nanoTime();
		for (int i = 0; i < 4; i++) {
			InkworkReader.read(strokes);
		}
		System.out.printf("a broken chain around dense strokes takes %.0f ms%n", (System.nanoTime() - start) / 4e6);
	}

	/** How often a symbol drawn before its ring is taken for a closed ring, which would lose it. */
	static void alone() {
		for (double wobble : new double[] {0, 0.3, 0.6, 1, 1.6}) {
			Random random = new Random(11);
			int rings = 0, count = 0;
			for (Symbol symbol : Symbol.values()) {
				for (int i = 0; i < 300; i++) {
					List<Stroke> strokes = draw(symbol, random.nextDouble() * Math.TAU, wobble, random);
					for (int drawn = 1; drawn <= strokes.size(); drawn++) {
						count++;
						rings += InkworkReader.read(strokes.subList(0, drawn)).stream().anyMatch(Inkwork::closed) ? 1 : 0;
					}
				}
			}
			System.out.printf("unfinished symbols taken for a closed ring, wobble %.1f: %d of %d%n", wobble, rings, count);
		}
	}

	/**
	 * How often what's left of a symbol, after rubbing out or rain or losing a block, passes for a different one. That would turn a
	 * working spell into another.
	 */
	static void parts() {
		for (double wobble : new double[] {0, 0.5, 1}) {
			Map<String, Integer> read = new ConcurrentHashMap<>();
			Map<String, Integer> forbidden = new ConcurrentHashMap<>();
			IntStream.range(0, Symbol.values().length * DRAWINGS).parallel().forEach(i -> {
				Symbol symbol = Symbol.values()[i / DRAWINGS];
				Random random = new Random(i * 17L + 3);
				List<Stroke> left = new ArrayList<>(draw(symbol, symbol.kind == Symbol.Kind.HEART ? random.nextDouble() * Math.TAU : 0, wobble, random));
				if (left.size() > 1 && i % 2 == 0) {
					left.remove(random.nextInt(left.size()));
				} else {
					// A piece out of one line, up to all of it but a stub.
					List<Dot> dots = left.remove(random.nextInt(left.size())).dots();
					int from = random.nextInt(dots.size()), to = Math.min(dots.size(), from + (int) (dots.size() * (0.3 + 0.6 * random.nextDouble())));
					for (List<Dot> piece : List.of(dots.subList(0, from), dots.subList(to, dots.size()))) {
						if (piece.size() > 1) {
							left.add(new Stroke(piece));
						}
					}
				}
				if (!left.isEmpty()) {
					SymbolReader.read(symbol.kind, left).filter(sign -> sign.symbol() != symbol).ifPresent(sign -> {
						read.merge(symbol + " as " + sign.symbol(), 1, Integer::sum);
						if (sign.symbol().forbidden) {
							forbidden.merge(symbol + " as " + sign.symbol(), 1, Integer::sum);
						}
					});
				}
			});
			System.out.printf("damaged symbols taken for another, wobble %.1f: %.2f%%, for a forbidden one: %s, most: %s%n", wobble, 100.0 * read.values().stream().mapToInt(n -> n).sum() / Symbol.values().length / DRAWINGS, forbidden,
				read.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(8).toList());
		}
	}

	/** How often a plain shape, drawn in a mark's or a heart's place, passes for a symbol. */
	static void plain() {
		Map<String, Integer> read = new ConcurrentHashMap<>();
		IntStream.range(0, 3000).parallel().forEach(i -> {
			Random random = new Random(i * 7L + 5);
			String[] names = {"line", "cross", "circle"};
			List<Stroke> strokes = new ArrayList<>();
			double turn = random.nextDouble() * Math.TAU, wide = 1 + 0.12 * random.nextGaussian();
			for (int s = 0; s < (i % 3 == 1 ? 2 : 1); s++) {
				List<Dot> dots = new ArrayList<>();
				for (int d = 0; d <= 30; d++) {
					double t = d / 30.0, angle = turn + s * Math.PI / 2;
					double x = i % 3 == 2 ? 10 * wide * Math.cos(turn + t * 6.5) : (20 * t - 10) * Math.cos(angle);
					double y = i % 3 == 2 ? 10 * Math.sin(turn + t * 6.5) : (20 * t - 10) * Math.sin(angle);
					dots.add(new Dot((float) (x + 0.2 * random.nextGaussian()), (float) (y + 0.2 * random.nextGaussian())));
				}
				strokes.add(new Stroke(dots));
			}
			for (Symbol.Kind kind : Symbol.Kind.values()) {
				SymbolReader.read(kind, strokes).ifPresent(r -> read.merge(names[i % 3] + " as " + r.symbol(), 1, Integer::sum));
			}
		});
		System.out.println("plain shapes read as symbols, of 1000 each: " + new TreeMap<>(read));
	}

	static String outcome(Symbol symbol, double wobble, Random random) {
		double turn = random.nextDouble() * Math.TAU;
		var reading = SymbolReader.read(symbol.kind, draw(symbol, turn, wobble, random));
		if (reading.isEmpty()) {
			return symbol + " -> blot";
		}
		if (reading.get().symbol() != symbol) {
			return symbol + " -> " + reading.get().symbol();
		}
		boolean turnedWrong = Math.abs(Math.IEEEremainder(reading.get().turn() - turn, Math.TAU)) > Math.PI / 4;
		return symbol.kind == Symbol.Kind.MARK && turnedWrong ? symbol + " wrong way round" : "right";
	}

	/** Uneven scale, a slant, corners out of place and a shaky hand, with strokes in any order and direction. */
	static List<Stroke> draw(Symbol symbol, double turn, double wobble, Random random) {
		double sx = 1 + 0.12 * wobble * random.nextGaussian(), sy = 1 + 0.12 * wobble * random.nextGaussian(), slant = 0.1 * wobble * random.nextGaussian();
		double cos = Math.cos(turn), sin = Math.sin(turn);
		List<Stroke> strokes = new ArrayList<>();
		for (Stroke stroke : symbol.shape) {
			double ox = 0.6 * wobble * random.nextGaussian(), oy = 0.6 * wobble * random.nextGaussian();
			List<double[]> corners = new ArrayList<>();
			for (Dot dot : stroke.dots()) {
				corners.add(new double[] {dot.x() + ox + 0.7 * wobble * random.nextGaussian(), dot.y() + oy + 0.7 * wobble * random.nextGaussian()});
			}
			List<Dot> dots = new ArrayList<>();
			for (int c = 1; c < corners.size(); c++) {
				for (int s = c == 1 ? 0 : 1; s <= 8; s++) {
					double t = s / 8.0;
					double x = corners.get(c - 1)[0] * (1 - t) + corners.get(c)[0] * t + 0.15 * wobble * random.nextGaussian();
					double y = corners.get(c - 1)[1] * (1 - t) + corners.get(c)[1] * t + 0.15 * wobble * random.nextGaussian();
					x = x * sx + y * slant;
					y = y * sy;
					dots.add(new Dot((float) (x * cos - y * sin), (float) (x * sin + y * cos)));
				}
			}
			if (random.nextBoolean()) {
				Collections.reverse(dots);
			}
			strokes.add(new Stroke(dots));
		}
		Collections.shuffle(strokes, random);
		return strokes;
	}

	static List<Stroke> scribble(Random random) {
		List<Stroke> strokes = new ArrayList<>();
		for (int s = 0, n = 1 + random.nextInt(3); s < n; s++) {
			double x = 20 * random.nextDouble() - 10, y = 20 * random.nextDouble() - 10, heading = random.nextDouble() * Math.TAU, bend = 0;
			List<Dot> dots = new ArrayList<>();
			for (int i = 0, length = 10 + random.nextInt(40); i < length; i++) {
				dots.add(new Dot((float) x, (float) y));
				bend = bend * 0.8 + 0.35 * random.nextGaussian();
				heading += bend;
				x += Math.cos(heading);
				y += Math.sin(heading);
			}
			strokes.add(new Stroke(dots));
		}
		return strokes;
	}
}
