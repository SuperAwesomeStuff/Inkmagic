package com.superawesomestuff.inkmagic.client.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** The same as {@link ServerPlayClientTest}, in a singleplayer world. */
public class SingleplayerPlayClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getConnection().waitForChunksRender();
			WorldPlay.play(context, singleplayer.getServer(), "singleplayer");
			PagePlay.play(context, singleplayer.getServer(), "singleplayer");
			EchoPlay.play(context, singleplayer.getServer(), "singleplayer");
			ThresholdPlay.play(context, singleplayer.getServer(), "singleplayer");
			SurfacePlay.play(context, singleplayer.getServer(), "singleplayer");
			CharmPlay.play(context, singleplayer.getServer(), "singleplayer");
			CopybookPlay.play(context, singleplayer.getServer(), "singleplayer");
		}
	}
}
