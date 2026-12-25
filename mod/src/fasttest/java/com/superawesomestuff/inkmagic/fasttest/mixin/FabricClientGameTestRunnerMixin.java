package com.superawesomestuff.inkmagic.fasttest.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.superawesomestuff.inkmagic.fasttest.FastTests;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.impl.client.gametest.FabricClientGameTestRunner;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FabricClientGameTestRunner.class)
class FabricClientGameTestRunnerMixin {
	@ModifyReturnValue(method = "getTestsToRun", at = @At("RETURN"))
	private static List<EntrypointContainer<FabricClientGameTest>> onlyThisGroup(List<EntrypointContainer<FabricClientGameTest>> tests) {
		return FastTests.group(tests);
	}
}
