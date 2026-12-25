package com.superawesomestuff.inkmagic.page;

import com.superawesomestuff.inkmagic.Inkmagic;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player put the pen down. The server decides what the drawing says. */
public record SavePage(PageDrawing drawing) implements CustomPacketPayload {
	public static final Type<SavePage> TYPE = new Type<>(Inkmagic.id("save_page"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SavePage> CODEC = StreamCodec.composite(PageDrawing.STREAM_CODEC, SavePage::drawing, SavePage::new);

	@Override
	public Type<SavePage> type() {
		return TYPE;
	}
}
