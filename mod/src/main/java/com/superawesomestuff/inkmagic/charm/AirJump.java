package com.superawesomestuff.inkmagic.charm;

import com.superawesomestuff.inkmagic.Inkmagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player pressed jump in mid-air, which only their own game knows. */
public record AirJump() implements CustomPacketPayload {
	public static final Type<AirJump> TYPE = new Type<>(Inkmagic.id("air_jump"));
	public static final StreamCodec<ByteBuf, AirJump> CODEC = StreamCodec.unit(new AirJump());

	@Override
	public Type<AirJump> type() {
		return TYPE;
	}
}
