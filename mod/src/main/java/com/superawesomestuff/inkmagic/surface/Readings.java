package com.superawesomestuff.inkmagic.surface;

import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;

/**
 * Reads drawings on blocks off the server thread, in the order they asked. Only a few at once, because they share their threads
 * with the rest of the game. A drawing that changes all the time goes to the back each time, so it can't keep others waiting.
 * Only used on the server thread.
 */
final class Readings {
	private static final int MOST_AT_ONCE = 2;
	private static final LinkedHashSet<InkworkEntity> WAITING = new LinkedHashSet<>();
	private static int running;

	private Readings() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			WAITING.clear();
			InkworkEntity.WORKING.clear();
			running = 0;
		});
	}

	static void ask(InkworkEntity drawing, MinecraftServer server) {
		WAITING.add(drawing);
		next(server);
	}

	private static void next(MinecraftServer server) {
		while (running < MOST_AT_ONCE && !WAITING.isEmpty()) {
			InkworkEntity drawing = WAITING.removeFirst();
			if (drawing.isRemoved()) {
				continue;
			}
			running++;
			List<Stroke> strokes = drawing.strokes();
			CompletableFuture.supplyAsync(() -> InkworkReader.read(strokes), Util.backgroundExecutor()).whenCompleteAsync((inkworks, error) -> {
				running--;
				if (error != null) {
					Inkmagic.LOGGER.error("Couldn't read a drawing at {}", drawing.blockPosition(), error);
				} else {
					drawing.understand(strokes, inkworks);
				}
				next(server);
			}, server);
		}
	}
}
