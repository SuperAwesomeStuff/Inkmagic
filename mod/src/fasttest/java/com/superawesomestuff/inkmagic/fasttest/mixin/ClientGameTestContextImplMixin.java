package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.superawesomestuff.inkmagic.fasttest.FastTests;
import net.fabricmc.fabric.impl.client.gametest.context.ClientGameTestContextImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientGameTestContextImpl.class)
class ClientGameTestContextImplMixin {
	@Inject(method = "doTakeScreenshot", at = @At("HEAD"))
	private void buildSectionsFirst(CallbackInfoReturnable<Object> cir) {
		((ClientGameTestContextImpl) (Object) this).runOnClient(FastTests::buildSections);
	}
}
