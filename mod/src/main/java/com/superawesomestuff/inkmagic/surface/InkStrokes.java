package com.superawesomestuff.inkmagic.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Ink on blocks, as packed dots: 64 steps to a block, up to 16 blocks either way. */
final class InkStrokes {
	private static final int STEPS = 64, MOST = 1023;

	static final StreamCodec<ByteBuf, List<Stroke>> STREAM = stream(InkworkReader.MOST_DOTS_READ).<List<Stroke>>apply(ByteBufCodecs.list(InkworkReader.MOST_STROKES_READ)).map(strokes -> {
		if (dots(strokes) > InkworkReader.MOST_DOTS_READ) {
			throw new DecoderException("Too much ink");
		}
		return strokes;
	}, strokes -> strokes);
	static final Codec<List<Stroke>> CODEC = Codec.INT.listOf(1, InkworkReader.MOST_DOTS_READ).xmap(InkStrokes::unpack, InkStrokes::pack).listOf(0, InkworkReader.MOST_STROKES_READ)
		.validate(strokes -> dots(strokes) <= InkworkReader.MOST_DOTS_READ ? DataResult.success(strokes) : DataResult.error(() -> "Too much ink"));

	private InkStrokes() {
	}

	static StreamCodec<ByteBuf, Stroke> stream(int mostDots) {
		return ByteBufCodecs.VAR_INT.<List<Integer>>apply(ByteBufCodecs.list(mostDots)).map(InkStrokes::unpack, InkStrokes::pack);
	}

	static float length(List<Stroke> strokes) {
		return (float) strokes.stream().mapToDouble(Stroke::length).sum();
	}

	static int dots(List<Stroke> strokes) {
		return strokes.stream().mapToInt(stroke -> stroke.dots().size()).sum();
	}

	private static Stroke unpack(List<Integer> packed) {
		return new Stroke(packed.stream().map(dot -> new Dot((float) ((dot >> 11 & 2047) - 1024) / STEPS, (float) ((dot & 2047) - 1024) / STEPS)).toList());
	}

	private static List<Integer> pack(Stroke stroke) {
		return stroke.dots().stream().map(dot -> step(dot.x()) << 11 | step(dot.y())).toList();
	}

	private static int step(float blocks) {
		return Math.clamp(Math.round(blocks * STEPS), -MOST, MOST) + 1024;
	}
}
