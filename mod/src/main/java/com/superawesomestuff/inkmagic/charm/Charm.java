package com.superawesomestuff.inkmagic.charm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A page fixed to an item.
 *
 * @param worn how much of its ink is used up, from 0 to 1
 */
public record Charm(PageDrawing drawing, float worn) {
	public static final Codec<Charm> CODEC = RecordCodecBuilder.create(i -> i.group(
		PageDrawing.CODEC.fieldOf("drawing").forGetter(Charm::drawing),
		Codec.floatRange(0, 1).optionalFieldOf("worn", 0F).forGetter(Charm::worn)
	).apply(i, Charm::new));
	public static final StreamCodec<ByteBuf, Charm> STREAM_CODEC = StreamCodec.composite(PageDrawing.STREAM_CODEC, Charm::drawing, ByteBufCodecs.FLOAT, Charm::worn, Charm::new);
}
