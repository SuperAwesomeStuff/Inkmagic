package com.superawesomestuff.inkmagic.surface;

import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.Stroke;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Where the player moved their pen over the side of a block.
 *
 * @param rubs takes ink away instead of drawing
 */
public record PenStroke(Surface surface, Stroke stroke, boolean rubs) implements CustomPacketPayload {
	public static final Type<PenStroke> TYPE = new Type<>(Inkmagic.id("pen_stroke"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PenStroke> CODEC = StreamCodec.composite(
		Surface.STREAM_CODEC, PenStroke::surface, InkStrokes.STROKE_STREAM, PenStroke::stroke, ByteBufCodecs.BOOL, PenStroke::rubs, PenStroke::new);

	@Override
	public Type<PenStroke> type() {
		return TYPE;
	}
}
