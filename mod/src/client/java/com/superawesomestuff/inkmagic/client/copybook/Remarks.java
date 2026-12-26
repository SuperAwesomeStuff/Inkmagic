package com.superawesomestuff.inkmagic.client.copybook;

import com.superawesomestuff.inkmagic.copybook.Copybook;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.Symbol;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** What a teacher would say about a practice sheet: what it reads as, how neat it is, and the one thing to work on next. */
final class Remarks {
	private static final float GOOD = 0.8F;

	private Remarks() {
	}

	static List<Component> on(List<Inkwork> inkworks, Set<Symbol> found) {
		if (inkworks.isEmpty()) {
			return List.of(advice("no_ring"));
		}
		List<Component> remarks = new ArrayList<>();
		for (Inkwork inkwork : inkworks) {
			remarks.add(line("ring", percent(inkwork.ring().roundness())));
			signs(inkwork).collect(Collectors.groupingBy(sign -> what(sign, found), LinkedHashMap::new, Collectors.toList())).forEach((what, signs) ->
				remarks.add(line(signs.size() == 1 ? "sign" : "signs", what, percent((float) signs.stream().mapToDouble(Inkwork.Sign::clarity).average().orElseThrow()), signs.size())));
			if (!inkwork.blots().isEmpty()) {
				remarks.add(line("blots", inkwork.blots().size()));
			}
			remarks.add(line("neatness", percent(inkwork.neatness())).withStyle(ChatFormatting.GREEN));
			remarks.add(next(inkwork, found));
		}
		return remarks;
	}

	private static Component what(Inkwork.Sign sign, Set<Symbol> found) {
		// The name of a symbol is only given away by a spell that works.
		Component name = found.contains(sign.symbol()) ? Copybook.name(sign.symbol()) : Component.translatable("inkmagic.copybook.unknown");
		return sign.symbol().kind == Symbol.Kind.MARK && sign.symbol() != Symbol.VANE && sign.reversed() ? line("reversed", name) : name;
	}

	private static Component next(Inkwork inkwork, Set<Symbol> found) {
		if (!inkwork.blots().isEmpty()) {
			return advice("blots");
		}
		if (inkwork.hearts().isEmpty()) {
			return advice("no_heart");
		}
		Inkwork.Sign worst = signs(inkwork).min(Comparator.comparingDouble(Inkwork.Sign::clarity)).orElseThrow();
		if (inkwork.ring().roundness() < GOOD && inkwork.ring().roundness() <= worst.clarity()) {
			return advice("uneven");
		}
		if (worst.clarity() < GOOD) {
			return found.contains(worst.symbol()) ? advice("unclear", Copybook.name(worst.symbol())) : advice("unknown");
		}
		return advice(inkwork.closed() ? "closed" : "open");
	}

	private static Stream<Inkwork.Sign> signs(Inkwork inkwork) {
		return Stream.concat(inkwork.hearts().stream(), inkwork.marks().stream());
	}

	private static int percent(float part) {
		return Math.round(100 * part);
	}

	private static MutableComponent line(String key, Object... values) {
		return Component.translatable("inkmagic.practice." + key, values);
	}

	private static MutableComponent advice(String key, Object... values) {
		return Component.translatable("inkmagic.practice.advice." + key, values).withStyle(ChatFormatting.AQUA);
	}
}
