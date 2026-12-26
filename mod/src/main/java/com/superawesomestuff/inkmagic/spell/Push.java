package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.Inkmagic;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Tells a player's own game that a spell pushes them. Only that game knows their speed, so only it can add to it. */
public record Push(Vec3 motion) implements CustomPacketPayload {
	public static final Type<Push> TYPE = new Type<>(Inkmagic.id("push"));
	public static final StreamCodec<RegistryFriendlyByteBuf, Push> CODEC = StreamCodec.composite(Vec3.STREAM_CODEC, Push::motion, Push::new);
	private static final double FASTEST = 3;

	/** The speed after the push. A push up catches a fall first. */
	public Vec3 on(Vec3 moving) {
		Vec3 pushed = (this.motion.y > 0 && moving.y < 0 ? new Vec3(moving.x, 0, moving.z) : moving).add(this.motion);
		double most = Math.max(FASTEST, moving.length());
		return pushed.length() > most ? pushed.normalize().scale(most) : pushed;
	}

	@Override
	public Type<Push> type() {
		return TYPE;
	}
}
