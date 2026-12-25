package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.device.GpuSurface;
import com.superawesomestuff.inkmagic.fasttest.FastTests;
import com.superawesomestuff.inkmagic.fasttest.Packets;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
class MinecraftMixin {
	@Shadow
	@Final
	public GameRenderer gameRenderer;
	@Unique
	private long lastTickNanos;

	@Inject(method = "runTick", at = @At("HEAD"))
	private void pace(CallbackInfo ci) {
		FastTests.startTick((Minecraft) (Object) this);
		if (FastTests.running()) {
			LockSupport.parkNanos(this.lastTickNanos + FastTests.tickNanos() - System.nanoTime());
			this.lastTickNanos = System.nanoTime();
		}
	}

	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/PacketProcessor;processQueuedPackets()V"))
	private void waitForServerTick(CallbackInfo ci) {
		if (FastTests.running()) {
			Packets.waitForServerTick();
		}
	}

	/** Without a surface texture, the frame isn't copied to the window. */
	@WrapWithCondition(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;acquireNextTexture()V"))
	private boolean showInWindow(GpuSurface surface) {
		return !FastTests.running();
	}

	@Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render()V"))
	private void useTinyCanvas(CallbackInfo ci) {
		if (FastTests.running()) {
			var window = this.gameRenderer.gameRenderState().windowRenderState;
			window.width = FastTests.CANVAS_WIDTH;
			window.height = FastTests.CANVAS_HEIGHT;
		}
	}

	@WrapWithCondition(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/FramerateLimiter;limitDisplayFPS(I)V"))
	private boolean limitFrameRate(int limit) {
		return false;
	}
}
