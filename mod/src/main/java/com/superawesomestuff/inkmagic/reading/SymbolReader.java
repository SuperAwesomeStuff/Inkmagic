package com.superawesomestuff.inkmagic.reading;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Works out which symbol a group of strokes is, if it's clearly one. */
public final class SymbolReader {
	// The limits come from tools/reading/accuracy.sh: looser ones mostly let scribbles through.
	/** Further than this from every symbol is a blot. */
	private static final float WORST = 0.07F, WORST_FORBIDDEN = 0.05F;
	/** As close as a careful hand gets. */
	private static final float BEST = 0.015F;
	/** How far the amount of ink for its size may be from the symbol's, as a logarithm. */
	private static final double INK = 0.3;
	/** A second symbol this close behind makes it a guess, so it's a blot. */
	private static final float LEAD = 0.006F;
	private static final int ROUGH = 12, FINE = 32;
	/** How many symbols, and how many turns of each, are compared in detail after the rough comparison. */
	private static final int SYMBOLS = 4, TURNS = 3;
	private static final List<Template> HEARTS = templates(Symbol.Kind.HEART, 24);
	private static final List<Template> MARKS = templates(Symbol.Kind.MARK, 24);

	private record Template(Symbol symbol, double turn, Cloud rough, Cloud fine, double ink) {
	}

	/** What isn't a symbol however well it's drawn. Without these, a line would be read as whichever symbol is mostly line. */
	private static final List<Cloud> PLAIN = plain();

	private record Candidate(Template template, float distance) {
	}

	/**
	 * @param turn how far the symbol is turned clockwise from how it's defined, in radians
	 * @param clarity 1 is a perfect copy and 0 is barely readable
	 */
	public record Reading(Symbol symbol, double turn, float clarity) {
	}

	private SymbolReader() {
	}

	private static List<Cloud> plain() {
		List<Cloud> shapes = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			shapes.add(Cloud.of(List.of(new Stroke(List.of(new Dot(-1, 0), new Dot(1, 0)))), Math.PI * i / 12, FINE));
		}
		List<Stroke> cross = List.of(new Stroke(List.of(new Dot(-1, 0), new Dot(1, 0))), new Stroke(List.of(new Dot(0, -1), new Dot(0, 1))));
		for (int i = 0; i < 6; i++) {
			shapes.add(Cloud.of(cross, Math.PI / 2 * i / 6, FINE));
		}
		for (float width : new float[] {1, 0.8F, 0.6F}) {
			List<Dot> oval = new ArrayList<>();
			for (int i = 0; i <= 32; i++) {
				oval.add(new Dot(width * (float) Math.cos(Math.TAU * i / 32), (float) Math.sin(Math.TAU * i / 32)));
			}
			for (int i = 0; i < (width == 1 ? 1 : 6); i++) {
				shapes.add(Cloud.of(List.of(new Stroke(oval)), Math.PI * i / 6, FINE));
			}
		}
		return List.copyOf(shapes);
	}

	private static List<Template> templates(Symbol.Kind kind, int turns) {
		List<Template> templates = new ArrayList<>();
		for (Symbol symbol : Symbol.values()) {
			for (int i = 0; symbol.kind == kind && i < turns; i++) {
				double turn = Math.TAU * i / turns;
				templates.add(new Template(symbol, turn, Cloud.of(symbol.shape, turn, ROUGH), Cloud.of(symbol.shape, turn, FINE), ink(symbol.shape)));
			}
		}
		return List.copyOf(templates);
	}

	/** How much line there is for the symbol's size. Scribbles fill the same space with more or less of it. */
	private static double ink(List<Stroke> strokes) {
		double length = 0, x = 0, y = 0, reach = 1e-6;
		int dots = 0;
		for (Stroke stroke : strokes) {
			length += stroke.length();
			for (Dot dot : stroke.dots()) {
				x += dot.x();
				y += dot.y();
				dots++;
			}
		}
		Dot middle = new Dot((float) (x / dots), (float) (y / dots));
		for (Stroke stroke : strokes) {
			for (Dot dot : stroke.dots()) {
				reach = Math.max(reach, middle.distanceTo(dot));
			}
		}
		return Math.max(1e-6, length / reach);
	}

	private static List<Template> likely(List<Template> templates, List<Stroke> strokes) {
		Cloud drawn = Cloud.of(strokes, 0, ROUGH);
		Map<Symbol, List<Candidate>> bySymbol = new EnumMap<>(Symbol.class);
		for (Template template : templates) {
			bySymbol.computeIfAbsent(template.symbol, s -> new ArrayList<>()).add(new Candidate(template, drawn.distanceTo(template.rough)));
		}
		bySymbol.values().forEach(turns -> turns.sort(Comparator.comparingDouble(Candidate::distance)));
		return bySymbol.values().stream()
			.sorted(Comparator.comparingDouble(turns -> turns.getFirst().distance()))
			.limit(SYMBOLS)
			.flatMap(turns -> turns.stream().limit(TURNS))
			.map(Candidate::template)
			.toList();
	}

	public static Optional<Reading> read(Symbol.Kind kind, List<Stroke> strokes) {
		Cloud drawn = Cloud.of(strokes, 0, FINE);
		Template best = null;
		float distance = Float.MAX_VALUE, runnerUp = Float.MAX_VALUE;
		for (Template template : likely(kind == Symbol.Kind.HEART ? HEARTS : MARKS, strokes)) {
			float d = drawn.distanceTo(template.fine);
			if (d < distance) {
				if (best != null && best.symbol != template.symbol) {
					runnerUp = distance;
				}
				best = template;
				distance = d;
			} else if (best.symbol != template.symbol) {
				runnerUp = Math.min(runnerUp, d);
			}
		}
		float closest = distance;
		if (PLAIN.stream().anyMatch(shape -> drawn.distanceTo(shape) <= closest)) {
			return Optional.empty();
		}
		if (distance > (best.symbol.forbidden ? WORST_FORBIDDEN : WORST) || runnerUp - distance < LEAD || Math.abs(Math.log(ink(strokes) / best.ink)) > INK) {
			return Optional.empty();
		}
		return Optional.of(new Reading(best.symbol, best.turn, Math.clamp((WORST - distance) / (WORST - BEST), 0F, 1F)));
	}
}
