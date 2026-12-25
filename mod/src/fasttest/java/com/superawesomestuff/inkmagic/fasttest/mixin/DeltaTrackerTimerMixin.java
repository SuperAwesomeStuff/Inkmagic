package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.superawesomestuff.inkmagic.fasttest.FastTests;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every pass of the game loop is one tick, however long it took. */
@Mixin(DeltaTracker.Timer.class)
class DeltaTrackerTimerMixin {
	/** Frames show the end of the tick, not a moment halfway. */
	@Unique
	private static final float END_OF_TICK = 0.999F;
	@Shadow
	private float deltaTicks;
	@Shadow
	private float deltaTickResidual;
	@Shadow
	private long lastMs;

	@Inject(method = "advanceGameTime", at = @At("HEAD"), cancellable = true)
	private void oneTick(long currentMs, CallbackInfoReturnable<Integer> cir) {
		if (FastTests.running()) {
			this.deltaTicks = 1;
			this.deltaTickResidual = END_OF_TICK;
			this.lastMs = currentMs;
			cir.setReturnValue(1);
		}
	}
}
