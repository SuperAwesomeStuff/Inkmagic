package com.superawesomestuff.inkmagic.surface;

import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.Stroke;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** All the ink of a drawing, sent when a player comes near it and whenever it changes. */
public record ShowInkwork(int entity, Surface surface, List<Stroke> strokes) implements CustomPacketPayload {
	public static final Type<ShowInkwork> TYPE = new Type<>(Inkmagic.id("show_inkwork"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShowInkwork> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ShowInkwork::entity, Surface.STREAM_CODEC, ShowInkwork::surface, InkStrokes.STREAM, ShowInkwork::strokes, ShowInkwork::new);

	@Override
	public Type<ShowInkwork> type() {
		return TYPE;
	}
}
