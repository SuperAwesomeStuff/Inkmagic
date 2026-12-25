package com.superawesomestuff.inkmagic.page;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The ink on a page.
 *
 * @param version the {@link InkworkReader#VERSION} it was drawn with
 * @param strokes with dots from 0 to {@link #SIZE} both ways
 */
public record PageDrawing(int version, List<Stroke> strokes) {
	/** A dot fits in two bytes each way, and is finer than a pixel on any screen. */
	public static final int SIZE = 4095;
	/** A page is half a block wide, so a ring that fills it has a radius of a quarter. */
	public static final float BLOCKS = 0.5F / SIZE;
	public static final PageDrawing BLANK = new PageDrawing(InkworkReader.VERSION, List.of());

	private static final Codec<Stroke> STROKE = Codec.INT.listOf(1, InkworkReader.MOST_DOTS_READ).xmap(PageDrawing::unpack, PageDrawing::pack);
	public static final Codec<PageDrawing> CODEC = RecordCodecBuilder.<PageDrawing>create(i -> i.group(
		Codec.INT.fieldOf("version").forGetter(PageDrawing::version),
		STROKE.listOf(0, InkworkReader.MOST_STROKES_READ).fieldOf("strokes").forGetter(PageDrawing::strokes)
	).apply(i, PageDrawing::new)).validate(page -> page.dots() <= InkworkReader.MOST_DOTS_READ ? DataResult.success(page) : DataResult.error(() -> "Too much ink"));
	public static final StreamCodec<ByteBuf, PageDrawing> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, PageDrawing::version,
		ByteBufCodecs.VAR_INT.<List<Integer>>apply(ByteBufCodecs.list(InkworkReader.MOST_DOTS_READ)).map(PageDrawing::unpack, PageDrawing::pack)
			.apply(ByteBufCodecs.list(InkworkReader.MOST_STROKES_READ)), PageDrawing::strokes,
		PageDrawing::new).map(PageDrawing::checked, page -> page);

	public PageDrawing {
		strokes = List.copyOf(strokes);
	}

	private static PageDrawing checked(PageDrawing page) {
		if (page.dots() > InkworkReader.MOST_DOTS_READ) {
			throw new DecoderException("Too much ink: " + page.dots() + " dots");
		}
		return page;
	}

	public int dots() {
		return this.strokes.stream().mapToInt(stroke -> stroke.dots().size()).sum();
	}

	/** In page widths. */
	public float inkUsed() {
		float used = 0;
		for (Stroke stroke : this.strokes) {
			for (int i = 1; i < stroke.dots().size(); i++) {
				used += stroke.dots().get(i - 1).distanceTo(stroke.dots().get(i));
			}
		}
		return used / SIZE;
	}

	private static Stroke unpack(List<Integer> packed) {
		return new Stroke(packed.stream().map(dot -> new Dot(dot >> 12 & SIZE, dot & SIZE)).toList());
	}

	private static List<Integer> pack(Stroke stroke) {
		List<Integer> packed = new ArrayList<>(stroke.dots().size());
		for (Dot dot : stroke.dots()) {
			packed.add(Math.clamp(Math.round(dot.x()), 0, SIZE) << 12 | Math.clamp(Math.round(dot.y()), 0, SIZE));
		}
		return packed;
	}
}
