package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.Symbol;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What an inkwork does, whatever it's drawn on. It's worked out from the drawing alone, so the same drawing is always the
 * same spell.
 *
 * @param hearts what the magic is made of, without repeats. Empty for a ring with no heart
 * @param marks how much of each mark's meaning the spell has: 1 is one mark of ordinary size, and below 0 is reversed
 * @param power 1 is a ring that fills a page
 * @param steadiness from 0, which veers and sputters, to 1
 * @param seconds how long its ink lasts on a block, counting only the time it works
 * @param leanX towards the right of the drawing, from -1 to 1
 * @param leanY towards the bottom of the drawing, from -1 to 1
 */
public record Spell(List<Symbol> hearts, Map<Symbol, Float> marks, float power, float steadiness, float seconds, float leanX, float leanY) {
	public static final float MOST_POWER = 6;
	/** In blocks. */
	private static final float PAGE_RADIUS = 0.25F;
	private static final float ORDINARY_MARK = 0.3F, ORDINARY_HEART = 0.5F;
	private static final float MOST_OF_A_MARK = 6;

	/** @param radius of the ring, in blocks */
	public static Spell of(Inkwork inkwork, float radius) {
		Map<Symbol, Float> marks = new EnumMap<>(Symbol.class);
		float leanX = 0, leanY = 0, weight = 0;
		for (Inkwork.Sign mark : inkwork.marks()) {
			float amount = mark.size() / ORDINARY_MARK;
			marks.merge(mark.symbol(), mark.reversed() ? -amount : amount, Float::sum);
			weight += amount;
			if (mark.symbol() == Symbol.VANE) {
				leanX += amount * (float) Math.cos(mark.facing());
				leanY += amount * (float) Math.sin(mark.facing());
			} else {
				float out = (float) Math.hypot(mark.at().x(), mark.at().y());
				leanX += amount * mark.at().x() / out;
				leanY += amount * mark.at().y() / out;
			}
		}
		marks.replaceAll((mark, amount) -> Math.clamp(amount, -MOST_OF_A_MARK, MOST_OF_A_MARK));
		float neatness = inkwork.neatness();
		float steadiness = Math.clamp(neatness * 1.25F - 0.1F * inkwork.blots().size(), 0F, 1F);
		float heart = (float) inkwork.hearts().stream().mapToDouble(Inkwork.Sign::size).average().orElse(ORDINARY_HEART);
		float power = (float) Math.sqrt(radius / PAGE_RADIUS) * Math.clamp(heart / ORDINARY_HEART, 0.75F, 1.25F);
		float tarry = marks.getOrDefault(Symbol.TARRY, 0F);
		// Lasting longer spreads the same strength over more time, and reversed gathers it into less.
		power = Math.min(MOST_POWER, power * (float) Math.pow(0.85, tarry));
		float seconds = 300 * (0.25F + 1.75F * neatness) * (float) Math.pow(2, tarry);
		return new Spell(inkwork.hearts().stream().map(Inkwork.Sign::symbol).distinct().sorted().toList(), Map.copyOf(marks), power, steadiness, seconds,
			weight == 0 ? 0 : leanX / weight, weight == 0 ? 0 : leanY / weight);
	}

	/** The light it gives off while it works. */
	public int colour() {
		return this.hearts.isEmpty() ? 0 : Substance.of(this.hearts.getFirst()).colour;
	}

	public float amount(Symbol mark) {
		return this.marks.getOrDefault(mark, 0F);
	}
}
