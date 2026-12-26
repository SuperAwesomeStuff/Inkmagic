package com.superawesomestuff.inkmagic.surface;

import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.Stroke;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Where the player moved their pen over the side of a block. */
public record PenStroke(Surface surface, Stroke stroke, Kind kind) implements CustomPacketPayload {
	public enum Kind {
		/** A new line, or more of the one that ended where this starts. */
		DRAW, CONTINUE, RUB
	}

	/** Longer lines come in pieces. */
	public static final int MOST_DOTS = 512;
	public static final Type<PenStroke> TYPE = new Type<>(Inkmagic.id("pen_stroke"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PenStroke> CODEC = StreamCodec.composite(
		Surface.STREAM_CODEC, PenStroke::surface, InkStrokes.stream(MOST_DOTS), PenStroke::stroke,
		ByteBufCodecs.idMapper(id -> Kind.values()[Math.floorMod(id, Kind.values().length)], Kind::ordinal), PenStroke::kind, PenStroke::new);

	@Override
	public Type<PenStroke> type() {
		return TYPE;
	}
}
