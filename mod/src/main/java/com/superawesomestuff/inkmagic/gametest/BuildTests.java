package com.superawesomestuff.inkmagic.gametest;

import com.superawesomestuff.inkmagic.Inkmagic;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;

/** Run with {@code ./gradlew runGametest}. */
public class BuildTests {
	/** Gradle fills the version into fabric.mod.json. The Prism script and the release script find the jar by it. */
	@GameTest
	public void theVersionIsFilledIn(GameTestHelper helper) {
		String version = FabricLoader.getInstance().getModContainer(Inkmagic.MOD_ID).orElseThrow().getMetadata().getVersion().getFriendlyString();
		helper.assertTrue(version.matches("\\d+\\.\\d+\\.\\d+"), "The mod's version should be three numbers, not " + version);
		helper.succeed();
	}
}
