package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.superawesomestuff.inkmagic.fasttest.FastTests;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
class MinecraftServerMixin {
	@Shadow
	private long nextTickTimeNanos;

	/** Tasks that are ready still run first, up to a normal tick's length. */
	@Inject(method = "runServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;waitUntilNextTick()V"))
	private void startNextTickSoon(CallbackInfo ci) {
		this.nextTickTimeNanos = Math.min(this.nextTickTimeNanos, Util.getNanos() + FastTests.tickNanos());
	}
}
