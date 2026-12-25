package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionRenderDispatcher.RenderSection.class)
class RenderSectionMixin {
	/** Chunks fade in when they're first drawn, which can be in the screenshot itself. */
	@ModifyReturnValue(method = "getVisibility", at = @At("RETURN"))
	private float alreadyFadedIn(float visibility) {
		return 1;
	}
}
