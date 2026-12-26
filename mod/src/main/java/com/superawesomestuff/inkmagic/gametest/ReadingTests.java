package com.superawesomestuff.inkmagic.gametest;

import static com.superawesomestuff.inkmagic.gametest.Drawings.arc;
import static com.superawesomestuff.inkmagic.gametest.Drawings.ring;
import static com.superawesomestuff.inkmagic.gametest.Drawings.symbol;

import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Forbidden;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** What a drawing says. tools/reading/accuracy.sh measures how badly it can be drawn. */
public class ReadingTests {
	private static final double UP = -Math.PI / 2;

	/** Rubbing out, rain or a lost block must not turn a harmless spell into a forbidden one. */
	@GameTest
	public void whatsLeftOfASymbolIsNeverForbidden(GameTestHelper helper) {
		for (Symbol symbol : Symbol.values()) {
			if (symbol.kind == Symbol.Kind.HEART && !Forbidden.HEARTS.contains(symbol) && symbol.shape.size() > 1) {
				for (int i = 0; i < 24 * symbol.shape.size(); i++) {
					List<Stroke> strokes = new ArrayList<>(Drawings.symbol(symbol, 0, 0, 0.5, Math.TAU * (i / symbol.shape.size()) / 24));
					strokes.remove(i % symbol.shape.size());
					strokes.addAll(Drawings.ring(0));
					InkworkReader.read(strokes).forEach(inkwork -> inkwork.hearts().forEach(heart ->
						helper.assertFalse(Forbidden.HEARTS.contains(heart.symbol()), "A part of " + symbol + " reads as " + heart.symbol())));
				}
			}
		}
		helper.succeed();
	}

	@GameTest
	public void everySymbolIsReadInARing(GameTestHelper helper) {
		for (Symbol symbol : Symbol.values()) {
			boolean heart = symbol.kind == Symbol.Kind.HEART;
			Inkwork inkwork = read(helper, ring(0), heart ? symbol(symbol, 0, 0, 0.5, 1) : symbol(symbol, 0, -0.68, 0.3, 0));
			List<Inkwork.Sign> signs = heart ? inkwork.hearts() : inkwork.marks();
			helper.assertTrue(signs.size() == 1 && signs.getFirst().symbol() == symbol, symbol + " was read as " + inkwork);
			helper.assertTrue(inkwork.blots().isEmpty(), symbol + " left blots: " + inkwork);
		}
		helper.succeed();
	}

	@GameTest
	public void aRingWithAGapIsOpen(GameTestHelper helper) {
		helper.assertTrue(read(helper, ring(0)).ring().closed(), "A whole ring should be closed");
		Inkwork open = read(helper, ring(0.4));
		helper.assertTrue(!open.ring().closed(), "A ring with a gap should be open");
		helper.assertTrue(Math.abs(Math.IEEEremainder(open.ring().gapAt() + 0.2, Math.TAU)) < 0.05, "The gap should be just before the start, not at " + open.ring().gapAt());
		helper.succeed();
	}

	@GameTest
	public void aSecondStrokeClosesTheGap(GameTestHelper helper) {
		Inkwork closed = read(helper, ring(0.4), List.of(arc(Math.TAU - 0.45, Math.TAU + 0.05)));
		helper.assertTrue(closed.ring().closed(), "The stroke over the gap should close the ring: " + closed.ring());
		helper.succeed();
	}

	@GameTest
	public void aMarkPointingAtTheHeartIsReversed(GameTestHelper helper) {
		helper.assertTrue(!read(helper, ring(0), symbol(Symbol.LOFT, 0, -0.68, 0.3, 0)).marks().getFirst().reversed(), "Pointing out is the right way round");
		helper.assertTrue(read(helper, ring(0), symbol(Symbol.LOFT, 0, -0.68, 0.3, Math.PI)).marks().getFirst().reversed(), "Pointing in is reversed");
		Inkwork.Sign below = read(helper, ring(0), symbol(Symbol.LOFT, 0, 0.68, 0.3, Math.PI)).marks().getFirst();
		helper.assertTrue(!below.reversed(), "Below the heart, out is down");
		helper.succeed();
	}

	@GameTest
	public void orderAndDirectionDoNotMatter(GameTestHelper helper) {
		List<Stroke> strokes = new ArrayList<>(ring(0));
		strokes.addAll(symbol(Symbol.TIDE, 0, 0, 0.5, 0.3));
		strokes.addAll(symbol(Symbol.BLOOM, 0.68, 0, 0.3, -UP));
		List<Stroke> backwards = new ArrayList<>();
		for (Stroke stroke : strokes.reversed()) {
			List<Dot> dots = new ArrayList<>(stroke.dots());
			Collections.reverse(dots);
			backwards.add(new Stroke(dots));
		}
		Inkwork inkwork = read(helper, backwards);
		helper.assertTrue(inkwork.hearts().getFirst().symbol() == Symbol.TIDE && inkwork.marks().getFirst().symbol() == Symbol.BLOOM, "Read " + inkwork);
		helper.succeed();
	}

	/** Closing the ring casts the spell, so a mark drawn beside the gap mustn't. */
	@GameTest
	public void aMarkBesideTheGapLeavesItOpen(GameTestHelper helper) {
		for (Symbol symbol : Symbol.values()) {
			for (double out = 0.68; symbol.kind == Symbol.Kind.MARK && out < 0.85; out += 0.04) {
				for (double turn : new double[] {0, Math.PI}) {
					// The gap is centred on the right, just above the start of the ring.
					List<Stroke> mark = symbol(symbol, out * Math.cos(0.2), -out * Math.sin(0.2), 0.3, Math.PI / 2 - 0.2 + turn);
					helper.assertTrue(!read(helper, ring(0.4), mark).ring().closed(), symbol + " at " + out + " closed the ring");
				}
			}
		}
		helper.assertTrue(!read(helper, ring(0.4), List.of(arc(-0.5, 0.1, 85))).ring().closed(), "A loose line inside the ring closed it");
		helper.assertTrue(!read(helper, ring(0.4), List.of(arc(-0.5, 0.1, 118))).ring().closed(), "A loose line outside the ring closed it");
		helper.succeed();
	}

	@GameTest
	public void marksNearTheRingKeepTheirStrokes(GameTestHelper helper) {
		for (Symbol symbol : Symbol.values()) {
			for (double turn : new double[] {0, Math.PI}) {
				if (symbol.kind == Symbol.Kind.MARK) {
					List<Inkwork.Sign> marks = read(helper, ring(0), symbol(symbol, 0, -0.8, 0.3, turn)).marks();
					helper.assertTrue(marks.size() == 1 && marks.getFirst().symbol() == symbol && marks.getFirst().reversed() == turn > 0,
						symbol + " turned " + turn + " was read as " + marks);
				}
			}
		}
		helper.succeed();
	}

	@GameTest
	public void overshootingTheEndStillMakesARing(GameTestHelper helper) {
		List<Dot> dots = new ArrayList<>(arc(0, Math.TAU).dots());
		dots.add(new Dot(225, 105));
		helper.assertTrue(read(helper, List.of(new Stroke(dots))).ring().closed(), "The ring should be closed");
		helper.succeed();
	}

	@GameTest
	public void aRingInPiecesIsClosed(GameTestHelper helper) {
		for (int pieces = 2; pieces <= 12; pieces++) {
			List<Stroke> ring = new ArrayList<>();
			for (int i = 0; i < pieces; i++) {
				ring.add(arc(Math.TAU * i / pieces, Math.TAU * (i + 1) / pieces + 0.05));
			}
			helper.assertTrue(read(helper, ring).ring().closed(), "A ring in " + pieces + " pieces should be closed");
		}
		Inkwork bridged = read(helper, ring(0.8), List.of(arc(-0.85, -0.38), arc(-0.42, 0.05)));
		helper.assertTrue(bridged.ring().closed() && bridged.marks().isEmpty(), "Two short strokes should close the gap: " + bridged);
		helper.succeed();
	}

	@GameTest
	public void plainLinesAndCirclesAreBlots(GameTestHelper helper) {
		Inkwork circle = read(helper, ring(0), List.of(arc(0.7, 0.7 + Math.TAU, 25)));
		helper.assertTrue(circle.hearts().isEmpty() && circle.blots().size() == 1, "A circle in the middle was read as " + circle);
		Inkwork line = read(helper, ring(0), List.of(new Stroke(List.of(new Dot(100, 20), new Dot(101, 50)))));
		helper.assertTrue(line.marks().isEmpty() && line.blots().size() == 1, "A line was read as " + line);
		helper.succeed();
	}

	@GameTest
	public void hostileDrawingsAreRefused(GameTestHelper helper) {
		for (float bad : new float[] {Float.NaN, Float.POSITIVE_INFINITY, 1e36F}) {
			helper.assertTrue(InkworkReader.read(List.of(arc(0, Math.TAU), new Stroke(List.of(new Dot(bad, 0))))).isEmpty(), "A dot at " + bad + " should be refused");
		}
		Stroke bent = new Stroke(List.of(new Dot(0, 0), new Dot(1500, 9), new Dot(3000, 0)));
		read(helper, ring(0), List.of(bent));
		List<Stroke> strokes = new ArrayList<>(ring(0));
		for (int i = 0; i < InkworkReader.MOST_STROKES_READ; i++) {
			strokes.add(new Stroke(List.of(new Dot(100 + i % 9, 100 + i / 9F))));
		}
		helper.assertTrue(InkworkReader.read(strokes).isEmpty(), "Too many strokes shouldn't be read");
		helper.succeed();
	}

	@GameTest
	public void aScribbleIsABlotAndLessNeat(GameTestHelper helper) {
		List<Dot> scribble = new ArrayList<>();
		for (int i = 0; i < 40; i++) {
			scribble.add(new Dot(100 + (i * 37 % 23) - 11, 32 + (i * 17 % 19) - 9));
		}
		Inkwork inkwork = read(helper, ring(0), List.of(new Stroke(scribble)));
		helper.assertTrue(inkwork.blots().size() == 1 && inkwork.marks().isEmpty(), "Read " + inkwork);
		helper.assertTrue(inkwork.neatness() < read(helper, ring(0)).neatness(), "A blot should make it less neat");
		helper.succeed();
	}

	@GameTest
	public void aLineBetweenRingsMakesThemOneSpell(GameTestHelper helper) {
		List<Stroke> strokes = new ArrayList<>(Drawings.spell(Symbol.EMBER, Drawings.Mark.out(Symbol.LANCE)));
		for (Stroke stroke : Drawings.spell(Symbol.TIDE, Drawings.Mark.out(Symbol.LOFT))) {
			strokes.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(250 + dot.x() / 2, 50 + dot.y() / 2)).toList()));
		}
		helper.assertTrue(InkworkReader.read(strokes).size() == 2, "Without a line they are two spells");
		strokes.add(new Stroke(List.of(new Dot(201, 100), new Dot(225, 103), new Dot(251, 100))));
		List<Inkwork> inkworks = InkworkReader.read(strokes);
		Inkwork both = inkworks.getFirst();
		helper.assertTrue(inkworks.size() == 1 && both.hearts().size() == 2 && both.marks().size() == 2 && both.blots().isEmpty() && both.closed(), "Read " + inkworks);
		helper.assertTrue(Math.abs(both.radius() - Math.hypot(100, 50)) < 2, "It should be as big as both rings together, not " + both.radius());
		strokes.set(0, ring(0.4).getFirst());
		helper.assertTrue(!InkworkReader.read(strokes).getFirst().closed(), "One open ring should keep the other waiting");
		helper.succeed();
	}

	@GameTest
	public void ringsJoinAcrossAnyGap(GameTestHelper helper) {
		for (int[] line : new int[][] {{3, 0, 0}, {10, 0, 0}, {19, 0, 0}, {21, 0, 0}, {60, 0, 0}, {5, 20, 2}, {5, 2, 20}, {10, 20, 0}, {60, -10, -10}}) {
			int gap = line[0];
			List<Stroke> strokes = new ArrayList<>(Drawings.spell(Symbol.EMBER));
			for (Stroke stroke : Drawings.spell(Symbol.TIDE)) {
				strokes.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(200 + gap + dot.x(), dot.y())).toList()));
			}
			strokes.add(new Stroke(List.of(new Dot(200 - line[1], 100), new Dot(200 + gap + line[2], 100))));
			helper.assertTrue(InkworkReader.read(strokes).size() == 1, "A line should join rings " + gap + " apart when it overshoots by " + line[1] + " and " + line[2]);
		}
		helper.succeed();
	}

	/** Wherever each ring starts, and however many strokes it has. */
	@GameTest
	public void closeRingsWithoutALineStayApart(GameTestHelper helper) {
		for (int gap : new int[] {3, 10, 20, 40}) {
			for (int start = 0; start < 24; start++) {
				for (int pieces : new int[] {1, 2, 4}) {
					List<Stroke> strokes = new ArrayList<>();
					for (int side : new int[] {0, 1}) {
						List<Stroke> one = new ArrayList<>(symbol(side == 0 ? Symbol.EMBER : Symbol.TIDE, 0, 0, 0.5, 0));
						for (int i = 0; i < pieces; i++) {
							double from = Math.TAU * (start / 24.0 + (double) i / pieces);
							one.add(arc(from, from + Math.TAU / pieces + 0.05, 100.5));
						}
						one.forEach(stroke -> strokes.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(side * (200 + gap) + dot.x(), dot.y())).toList())));
					}
					helper.assertTrue(InkworkReader.read(strokes).size() == 2, "Rings " + gap + " apart in " + pieces + " pieces, started at " + start + ", became one");
					strokes.add(new Stroke(List.of(new Dot(200 + gap / 2F, 100), new Dot(200 + gap / 2F, 100))));
					helper.assertTrue(InkworkReader.read(strokes).size() == 2, "A dot between rings " + gap + " apart joined them");
				}
			}
		}
		helper.succeed();
	}

	@GameTest
	public void fourRingsInEachOfTwoRingsAreRead(GameTestHelper helper) {
		List<Stroke> strokes = new ArrayList<>();
		for (int side : new int[] {0, 1}) {
			strokes.add(new Stroke(arc(0, Math.TAU).dots().stream().map(dot -> new Dot(side * 300 + dot.x(), dot.y())).toList()));
			for (int i = 0; i < 4; i++) {
				double x = 100 + 300 * side + 55 * Math.cos(i * Math.PI / 2 + 0.7), y = 100 + 55 * Math.sin(i * Math.PI / 2 + 0.7);
				Drawings.spell(Symbol.values()[i]).forEach(stroke -> strokes.add(new Stroke(stroke.dots().stream()
					.map(dot -> new Dot((float) (x + (dot.x() - 100) * 0.33), (float) (y + (dot.y() - 100) * 0.33))).toList())));
			}
		}
		List<Inkwork> inkworks = InkworkReader.read(strokes);
		helper.assertTrue(inkworks.size() == 2 && inkworks.stream().allMatch(inkwork -> inkwork.hearts().size() == 4 && inkwork.blots().isEmpty()), "Read " + inkworks);
		helper.succeed();
	}

	@GameTest
	public void everyRingInARingIsRead(GameTestHelper helper) {
		List<Stroke> strokes = new ArrayList<>(ring(0));
		for (int side : new int[] {0, 1}) {
			for (Stroke stroke : Drawings.spell(side == 0 ? Symbol.EMBER : Symbol.TIDE)) {
				strokes.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(15 + 90 * side + dot.x() * 0.4F, 60 + dot.y() * 0.4F)).toList()));
			}
		}
		Inkwork inkwork = InkworkReader.read(strokes).getFirst();
		helper.assertTrue(inkwork.hearts().size() == 2 && inkwork.blots().isEmpty() && inkwork.rings().size() == 3, "Read " + inkwork);
		helper.succeed();
	}

	@GameTest
	public void aRingInARingAddsItsSymbols(GameTestHelper helper) {
		List<Stroke> strokes = new ArrayList<>(ring(0));
		for (Stroke stroke : Drawings.spell(Symbol.EMBER, Drawings.Mark.out(Symbol.LANCE), Drawings.Mark.in(Symbol.LOFT))) {
			strokes.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(55 + dot.x() * 0.45F, 55 + dot.y() * 0.45F)).toList()));
		}
		strokes.addAll(symbol(Symbol.BLOOM, 0, -0.75, 0.3, 0));
		List<Inkwork> inkworks = InkworkReader.read(strokes);
		Inkwork inkwork = inkworks.getFirst();
		helper.assertTrue(inkworks.size() == 1 && inkwork.hearts().size() == 1 && inkwork.marks().size() == 3 && inkwork.blots().isEmpty() && inkwork.closed(), "Read " + inkworks);
		helper.assertTrue(inkwork.marks().stream().filter(Inkwork.Sign::reversed).count() == 1, "Only Loft points at the heart: " + inkwork.marks());
		helper.assertTrue(Math.abs(inkwork.radius() - 100) < 1, "The outer ring sets the size, not " + inkwork.radius());
		strokes.set(0, ring(0.4).getFirst());
		helper.assertTrue(InkworkReader.read(strokes).size() == 1 && !InkworkReader.read(strokes).getFirst().closed(), "The inner ring should wait for the outer one");
		helper.succeed();
	}

	/** On a block, an empty ring pops as soon as it's closed, so a heart drawn before its ring mustn't look like one. */
	@GameTest
	public void noSymbolAloneIsARing(GameTestHelper helper) {
		for (Symbol symbol : Symbol.values()) {
			List<Stroke> strokes = symbol(symbol, 0, 0, 0.5, 0.3);
			for (int drawn = 1; drawn <= strokes.size(); drawn++) {
				helper.assertTrue(InkworkReader.read(strokes.subList(0, drawn)).isEmpty(), "The first " + drawn + " strokes of " + symbol + " were read as a ring");
			}
		}
		helper.succeed();
	}

	@GameTest
	public void ringsApartAreReadApart(GameTestHelper helper) {
		List<Stroke> strokes = new ArrayList<>(Drawings.spell(Symbol.EMBER, Drawings.Mark.out(Symbol.LANCE)));
		for (Stroke stroke : Drawings.spell(Symbol.TIDE)) {
			strokes.add(new Stroke(stroke.dots().stream().map(dot -> new Dot(250 + dot.x() / 2, dot.y() / 2)).toList()));
		}
		List<Inkwork> inkworks = InkworkReader.read(strokes);
		helper.assertTrue(inkworks.size() == 2 && inkworks.get(0).hearts().getFirst().symbol() == Symbol.EMBER && inkworks.get(0).marks().size() == 1
			&& inkworks.get(1).hearts().getFirst().symbol() == Symbol.TIDE && inkworks.get(1).marks().isEmpty() && inkworks.stream().allMatch(inkwork -> inkwork.blots().isEmpty()),
			"Read " + inkworks);
		helper.succeed();
	}

	@GameTest
	public void inkWithoutARingSaysNothing(GameTestHelper helper) {
		helper.assertTrue(InkworkReader.read(symbol(Symbol.EMBER, 0, 0, 0.5, 0)).isEmpty(), "A symbol alone isn't a ring");
		helper.assertTrue(InkworkReader.read(List.of(arc(0, Math.PI))).isEmpty(), "Half a circle isn't a ring");
		helper.assertTrue(InkworkReader.read(List.of(new Stroke(List.of(new Dot(1, 1))))).isEmpty(), "A dot isn't a ring");
		helper.assertTrue(InkworkReader.read(List.of()).isEmpty(), "Nothing isn't a ring");
		helper.succeed();
	}

	@SafeVarargs
	private static Inkwork read(GameTestHelper helper, List<Stroke>... parts) {
		List<Stroke> strokes = new ArrayList<>();
		for (List<Stroke> part : parts) {
			strokes.addAll(part);
		}
		return InkworkReader.read(strokes).stream().findFirst().orElseThrow(() -> helper.assertionException("No ring was found"));
	}
}
