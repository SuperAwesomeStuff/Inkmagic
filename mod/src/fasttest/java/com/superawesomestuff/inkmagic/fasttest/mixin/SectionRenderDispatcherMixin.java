package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.superawesomestuff.inkmagic.fasttest.FastTests;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SectionRenderDispatcher.class)
class SectionRenderDispatcherMixin {
	@WrapMethod(method = "runTask")
	private void countInProgress(Operation<Void> original) {
		FastTests.SECTIONS_IN_PROGRESS.incrementAndGet();
		try {
			original.call();
		} finally {
			FastTests.SECTIONS_IN_PROGRESS.decrementAndGet();
		}
	}
}
