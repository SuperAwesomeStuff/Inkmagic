package com.superawesomestuff.inkmagic.fasttest.mixin;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.impl.client.gametest.world.TestWorldBuilderImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TestWorldBuilderImpl.class)
class TestWorldBuilderImplMixin {
	/** Any free port, so several games can test side by side. */
	@Inject(method = "createServer(Ljava/util/Properties;)Lnet/fabricmc/fabric/api/client/gametest/v1/context/TestDedicatedServerContext;", at = @At("HEAD"))
	private void useFreePort(Properties properties, CallbackInfoReturnable<TestDedicatedServerContext> cir) throws IOException {
		try (ServerSocket socket = new ServerSocket(0)) {
			properties.putIfAbsent("server-port", String.valueOf(socket.getLocalPort()));
		}
	}
}
