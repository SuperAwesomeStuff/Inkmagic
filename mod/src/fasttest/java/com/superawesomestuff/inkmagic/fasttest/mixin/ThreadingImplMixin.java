package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.superawesomestuff.inkmagic.fasttest.Packets;
import net.fabricmc.fabric.impl.client.gametest.threading.ThreadingImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThreadingImpl.class)
class ThreadingImplMixin {
	@Inject(method = "runTick", at = @At("RETURN"))
	private static void waitForDelivery(CallbackInfo ci) {
		Packets.waitForDelivery();
	}

	/**
	 * The client must not start its next tick before the test thread has joined the phaser, or each waits for the other
	 * forever. In real time a tick is long enough for that.
	 */
	@Inject(method = "runTestThread", at = @At("RETURN"))
	private static void waitForTestThread(CallbackInfo ci) {
		while (ThreadingImpl.testThread != null && ThreadingImpl.PHASER.getRegisteredParties() < 2) {
			Thread.onSpinWait();
		}
	}
}
