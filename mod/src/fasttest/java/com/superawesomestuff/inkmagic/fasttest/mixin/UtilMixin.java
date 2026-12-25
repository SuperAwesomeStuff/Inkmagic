package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.superawesomestuff.inkmagic.fasttest.FastTests;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Util.class)
class UtilMixin {
	@Inject(method = "getMillis", at = @At("HEAD"), cancellable = true)
	private static void clientClock(CallbackInfoReturnable<Long> cir) {
		if (FastTests.running() && RenderSystem.isOnRenderThread()) {
			cir.setReturnValue(FastTests.clientMillis());
		}
	}
}
