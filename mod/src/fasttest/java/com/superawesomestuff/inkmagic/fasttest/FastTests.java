package com.superawesomestuff.inkmagic.fasttest;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.impl.client.gametest.threading.ThreadingImpl;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Runs the client game tests as fast as the machine can instead of in real time. Tests count ticks, so what they do and
 * check stays the same. Every tick still runs all the drawing code, but onto a tiny canvas; {@code takeScreenshot} draws
 * its own frame at full size.
 */
public final class FastTests {
	public static final long NORMAL_TICK_NANOS = 50_000_000;
	public static final int CANVAS_WIDTH = 64, CANVAS_HEIGHT = 36;

	private static final int NO_WORLD = Integer.MAX_VALUE;
	private static volatile int missingChunks;
	/** For how many ticks in a row the world, or the same number of chunks, has been missing. The server reads it too. */
	private static volatile int stuckTicks;

	private FastTests() {
	}

	public static boolean running() {
		return ThreadingImpl.testThread != null;
	}

	/**
	 * The shortest time this tick may take: none, unless a world or chunks have stopped making progress. They load on other
	 * threads while the tests' time limits count ticks, so ticks slow down to let them catch up. In a loaded world that lasts
	 * a second at most, because some far chunks never arrive, at normal speed either.
	 */
	public static long tickNanos() {
		int stuck = stuckTicks;
		if (!running()) {
			return NORMAL_TICK_NANOS;
		}
		if (stuck <= 5 || stuck > 100 && missingChunks != NO_WORLD) {
			return 0;
		}
		return stuck <= 100 ? 10_000_000 : NORMAL_TICK_NANOS;
	}

	private static int countMissingChunks(Minecraft client) {
		if (client.level == null || client.player == null || client.gui.screen() instanceof LevelLoadingScreen) {
			return NO_WORLD;
		}
		ChunkPos center = client.player.chunkPosition();
		int distance = client.options.getEffectiveRenderDistance();
		int missing = 0;
		for (int x = -distance; x <= distance; x++) {
			for (int z = -distance; z <= distance; z++) {
				if (ChunkTrackingView.isInViewDistance(0, 0, distance, x, z)
					&& client.level.getChunkSource().getChunk(center.x() + x, center.z() + z, ChunkStatus.FULL, false) == null) {
					missing++;
				}
			}
		}
		return missing;
	}

	/** The client's clock, which pop-ups, animations and double clicks go by: a normal tick's length further every tick. */
	private static long clientMillis;

	public static long clientMillis() {
		return clientMillis;
	}

	public static void startTick(Minecraft client) {
		clientMillis = running() ? clientMillis + 50 : Util.getMillis();
		int missing = countMissingChunks(client);
		stuckTicks = missing == 0 || missing != missingChunks ? 0 : stuckTicks + 1;
		missingChunks = missing;
	}

	/**
	 * The tests this game runs: the ones named in {@code -Dinkmagic.fasttest.only}, or all but the ones named in
	 * {@code -Dinkmagic.fasttest.except}. Names are separated by commas.
	 */
	public static List<EntrypointContainer<FabricClientGameTest>> group(List<EntrypointContainer<FabricClientGameTest>> tests) {
		String only = System.getProperty("inkmagic.fasttest.only");
		String except = System.getProperty("inkmagic.fasttest.except");
		String names = only != null ? only : except;
		if (names == null) {
			return tests;
		}
		Set<String> named = Set.of(names.split(","));
		var split = tests.stream().collect(Collectors.partitioningBy(test -> named.contains(name(test))));
		// Another mod beside ours may have a test of the same name, and then both run.
		if (split.get(true).stream().map(FastTests::name).distinct().count() != named.size() || split.get(only != null).isEmpty()) {
			throw new IllegalArgumentException("Some of these client tests don't exist, or there's nothing to run: " + names);
		}
		return split.get(only != null);
	}

	private static String name(EntrypointContainer<FabricClientGameTest> test) {
		return test.getDefinition().replaceFirst(".*\\.", "");
	}

	/** Chunk sections other threads are building right now. They have left the queue that hasRenderedAllSections looks at. */
	public static final AtomicInteger SECTIONS_IN_PROGRESS = new AtomicInteger();

	/** Draws frames, without ticking, until every chunk section in view is built. */
	public static void buildSections(Minecraft client) {
		long deadline = System.nanoTime() + 10_000_000_000L;
		for (int idle = 0; idle < 3; idle++) {
			client.renderFrame(true);
			if (client.level != null && (!client.levelRenderer.hasRenderedAllSections() || SECTIONS_IN_PROGRESS.get() > 0)) {
				idle = -1;
			}
			if (System.nanoTime() > deadline) {
				throw new AssertionError("The chunks in view weren't built within 10 seconds");
			}
			try {
				Thread.sleep(2);
			} catch (InterruptedException e) {
				throw new RuntimeException(e);
			}
		}
	}
}
