package com.yeyito.backrooms.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Screenshot walkthrough of every Backrooms UI. Run with ./gradlew runClientGameTest. */
public final class BackroomsQa implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		ctx.takeScreenshot("00-title");
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			ctx.takeScreenshot("01-world");
		}
	}
}
