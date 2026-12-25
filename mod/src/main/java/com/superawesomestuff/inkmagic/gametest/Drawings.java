package com.superawesomestuff.inkmagic.gametest;

import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import java.util.ArrayList;
import java.util.List;

/** Perfect drawings for tests, in a ring of radius 100 centred on (100, 100). */
final class Drawings {
	private Drawings() {
	}

	static List<Stroke> ring(double gap) {
		return List.of(arc(0, Math.TAU - gap));
	}

	static Stroke arc(double from, double to) {
		return arc(from, to, 100);
	}

	static Stroke arc(double from, double to, double radius) {
		List<Dot> dots = new ArrayList<>();
		for (int i = 0; i <= 60; i++) {
			double angle = from + (to - from) * i / 60;
			dots.add(new Dot((float) (100 + radius * Math.cos(angle)), (float) (100 + radius * Math.sin(angle))));
		}
		return new Stroke(dots);
	}

	/** At a place in ring radii from the centre, turned clockwise. */
	static List<Stroke> symbol(Symbol symbol, double x, double y, double size, double turn) {
		double scale = size * 100 / 24, cos = Math.cos(turn) * scale, sin = Math.sin(turn) * scale;
		return symbol.shape.stream().map(stroke -> new Stroke(stroke.dots().stream()
			.map(d -> new Dot((float) (100 + 100 * x + d.x() * cos - d.y() * sin), (float) (100 + 100 * y + d.x() * sin + d.y() * cos))).toList())).toList();
	}

	/** A heart with marks spread evenly around it, the first one at the top. */
	static List<Stroke> spell(Symbol heart, Mark... marks) {
		List<Stroke> strokes = new ArrayList<>(ring(0));
		strokes.addAll(symbol(heart, 0, 0, 0.5, 0));
		for (int i = 0; i < marks.length; i++) {
			double turn = Math.TAU * i / marks.length;
			strokes.addAll(symbol(marks[i].symbol, 0.68 * Math.sin(turn), -0.68 * Math.cos(turn), 0.3, turn + (marks[i].reversed ? Math.PI : 0)));
		}
		return strokes;
	}

	record Mark(Symbol symbol, boolean reversed) {
		static Mark out(Symbol symbol) {
			return new Mark(symbol, false);
		}

		static Mark in(Symbol symbol) {
			return new Mark(symbol, true);
		}
	}
}
