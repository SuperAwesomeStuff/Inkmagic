package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LoadingOverlay.class)
class LoadingOverlayMixin {
	/** Skips the two-second fade once the game has loaded. */
	@ModifyReturnValue(method = "fadeOutAnim", at = @At("RETURN"))
	private float alreadyFaded(float progress) {
		return progress < 0 ? progress : 2;
	}
}
