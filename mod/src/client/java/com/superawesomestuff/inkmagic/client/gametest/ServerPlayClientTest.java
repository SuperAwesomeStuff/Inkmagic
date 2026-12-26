package com.superawesomestuff.inkmagic.client.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;

/** Everything that has to work on a dedicated server, one after the other in one world, because opening a world takes longer than most tests. */
public class ServerPlayClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		try (TestDedicatedServerContext server = context.worldBuilder().createServer();
			TestDedicatedServerConnection connection = server.connect()) {
			connection.waitForChunksRender();
			WorldPlay.play(context, server, "server");
			PagePlay.play(context, server, "server");
			EchoPlay.play(context, server, "server");
			ThresholdPlay.play(context, server, "server");
			SurfacePlay.play(context, server, "server");
			CharmPlay.play(context, server, "server");
			CopybookPlay.play(context, server, "server");
		}
	}
}
