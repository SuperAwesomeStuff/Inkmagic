package com.superawesomestuff.inkmagic.reading;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything a drawing can say. Marks are defined as they look above the heart, so up is out of the ring.
 *
 * <p>No part of a symbol may look like another symbol, or a half-read drawing changes meaning. Check any change with
 * tools/reading/accuracy.sh.
 */
public enum Symbol {
	EMBER(Kind.HEART, "0,-10 9,8 -9,8 0,-10; 0,-3 0,14"),
	TIDE(Kind.HEART, "-10,-3 -6,-8 -1,-3 4,2 9,-3; -10,6 -6,1 -1,6 4,11 9,6"),
	LOAM(Kind.HEART, "-8,-8 8,-8 8,8 -8,8 -8,-8; -8,8 8,-8"),
	GALE(Kind.HEART, "0,0 2,-2 4,0 3,4 -1,5 -5,2 -5,-3 -1,-7 5,-7 9,-2 9,4"),
	GLOW(Kind.HEART, "0,-5 5,0 0,5 -5,0 0,-5; 0,-8 0,-13; 8,0 13,0; 0,8 0,13; -8,0 -13,0"),
	RIME(Kind.HEART, "0,-10 0,10; -9,-5 9,5; -9,5 9,-5"),
	VERDURE(Kind.HEART, "0,12 0,-2; 0,2 -4,-3 -10,-4 -9,2 -4,4 0,2; 0,-2 4,-7 10,-8 9,-2 4,0 0,-2"),
	VOLT(Kind.HEART, "4,-13 -5,1 5,-1 -4,13"),

	LANCE(Kind.MARK, "0,-12 0,10; -7,5 7,5"),
	BLOOM(Kind.MARK, "0,10 0,-8; -8,-8 -7,-1 0,3 7,-1 8,-8"),
	KNOT(Kind.MARK, "0,-1 4,-3 5,-7 2,-11 -2,-11 -5,-7 -4,-3 0,-1; 0,-1 0,10"),
	VANE(Kind.MARK, "0,10 0,-10 8,-1"),
	LOFT(Kind.MARK, "-8,0 0,-8 8,0; -8,9 0,1 8,9"),
	TARRY(Kind.MARK, "-9,5 -7,-3 0,-7 7,-3 9,5 -9,5"),
	HUSH(Kind.MARK, "-10,2 -7,7 -3,5 -3,0 -6,-5 0,-9 6,-5 3,0 3,5 7,7 10,2"),
	LATTICE(Kind.MARK, "-6,10 -6,-10 6,-10 6,10; -6,0 6,0");

	public enum Kind { HEART, MARK }

	public final Kind kind;
	public final List<Stroke> shape;

	Symbol(Kind kind, String shape) {
		this.kind = kind;
		List<Stroke> strokes = new ArrayList<>();
		for (String line : shape.split(";")) {
			List<Dot> dots = new ArrayList<>();
			for (String dot : line.trim().split(" ")) {
				String[] xy = dot.split(",");
				dots.add(new Dot(Float.parseFloat(xy[0]), Float.parseFloat(xy[1])));
			}
			strokes.add(new Stroke(dots));
		}
		this.shape = List.copyOf(strokes);
	}
}
