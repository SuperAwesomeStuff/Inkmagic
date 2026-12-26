package com.superawesomestuff.inkmagic.client.page;

import com.superawesomestuff.inkmagic.client.surface.InkworkRenderer;
import com.superawesomestuff.inkmagic.page.Flare;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Drawings that light up in the air as they're cast. They grow, drift away from the caster and fade. */
public final class Flares {
	private static final int TICKS = 14;
	private static final float GROWS = 0.6F;
	/** Next to a line on a block. */
	private static final float WIDTH = 0.15F;
	/** In blocks. Any further and the flare of a tool would sink into the wall it digs. */
	private static final float DRIFTS = 0.15F;
	private static final List<Lit> LIT = new ArrayList<>();
	private static long tick;
	private static @Nullable ClientLevel level;

	/** @param strokes in blocks from the middle of the page */
	private record Lit(Flare flare, List<Stroke> strokes, long since) {
	}

	private Flares() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Flare.TYPE, (flare, context) -> LIT.add(new Lit(flare, inBlocks(flare.drawing().strokes()), tick)));
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (minecraft.level != level) {
				level = minecraft.level;
				LIT.clear();
			} else if (!minecraft.isPaused()) {
				tick++;
			}
			LIT.removeIf(lit -> tick - lit.since >= TICKS);
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(Flares::draw);
	}

	private static void draw(LevelSubmitContext context) {
		Vec3 camera = context.levelState().cameraRenderState.pos;
		float now = tick + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		for (Lit lit : LIT) {
			Flare flare = lit.flare;
			float age = Math.clamp((now - lit.since) / TICKS, 0, 1), eased = 1 - (1 - age) * (1 - age), size = flare.size() * (1 + GROWS * eased);
			Vec3 at = flare.at().add(flare.out().scale(DRIFTS * eased));
			Function<Dot, Vec3> place = dot -> at.add(flare.right().scale(dot.x() * size)).add(flare.down().scale(dot.y() * size));
			// Its lines only show from the side they're drawn for, and the others are there for whoever stands across.
			float side = camera.subtract(at).dot(flare.down().cross(flare.right())) < 0 ? -1 : 1;
			InkworkRenderer.light(lit.strokes, place, flare.out(), camera, flare.colour(), 1 - age * age, side * WIDTH * flare.size(), context.poseStack(), context.submitNodeCollector());
		}
	}

	private static List<Stroke> inBlocks(List<Stroke> strokes) {
		return strokes.stream().map(stroke -> new Stroke(stroke.dots().stream()
			.map(dot -> new Dot((dot.x() - PageDrawing.SIZE / 2F) * PageDrawing.BLOCKS, (dot.y() - PageDrawing.SIZE / 2F) * PageDrawing.BLOCKS)).toList())).toList();
	}
}
