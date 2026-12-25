package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.superawesomestuff.inkmagic.fasttest.Packets;
import io.netty.channel.Channel;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
class ConnectionMixin {
	@Shadow
	private Channel channel;

	/** The tests' pretend players have an embedded channel, which leads nowhere. */
	@Inject(method = "sendPacket", at = @At("HEAD"))
	private void sent(CallbackInfo ci) {
		if (!(this.channel instanceof EmbeddedChannel)) {
			Packets.sent();
		}
	}

	@Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("RETURN"))
	private void received(CallbackInfo ci) {
		Packets.received();
	}

	@Inject(method = "channelInactive", at = @At("RETURN"))
	private void closed(CallbackInfo ci) {
		Packets.connectionClosed();
	}
}
