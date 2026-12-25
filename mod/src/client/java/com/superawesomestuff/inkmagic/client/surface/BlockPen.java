package com.superawesomestuff.inkmagic.client.surface;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.surface.PenStroke;
import com.superawesomestuff.inkmagic.surface.Surface;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** With a pen, the use button draws where the player looks and the attack button rubs out, for as long as it's held. */
public final class BlockPen {
	private enum Mode {
		DRAW(0.03F), RUB(0.08F);

		final float step;

		Mode(float step) {
			this.step = step;
		}
	}

	private static final int FRESH_INK = 0xFF5B4BD6, MOST_TICKS_WAITED = 20;
	private static @Nullable Mode mode;
	private static @Nullable Surface surface;
	private static List<Dot> line = new ArrayList<>();
	private static float inkLeft;
	/** The last line, shown until the server's drawing has it. */
	private static @Nullable PenStroke sent;
	private static int waited;

	private BlockPen() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (sent != null && ++waited > MOST_TICKS_WAITED) {
				sent = null;
			}
			if (mode != wanted(minecraft)) {
				lift();
			} else if (mode == Mode.RUB) {
				send();
			}
		});
		// Following the pen every frame instead of every tick keeps curves round.
		LevelRenderEvents.COLLECT_SUBMITS.register(BlockPen::follow);
	}

	public static void arrived() {
		sent = null;
	}

	private static @Nullable Mode wanted(Minecraft minecraft) {
		if (minecraft.player == null || minecraft.gui.screen() != null || !Surfaces.holdsPen(minecraft.player) || Pages.drawingHand(minecraft.player).isPresent()) {
			return null;
		}
		return minecraft.options.keyUse.isDown() ? Mode.DRAW : minecraft.options.keyAttack.isDown() ? Mode.RUB : null;
	}

	private static void follow(LevelSubmitContext context) {
		Minecraft minecraft = Minecraft.getInstance();
		Mode wanted = wanted(minecraft);
		if (mode != wanted) {
			lift();
			mode = wanted;
		}
		if (mode != null) {
			HitResult hit = minecraft.player.pick(minecraft.player.blockInteractionRange(), minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true), false);
			if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK && Surfaces.holdsInk(minecraft.level, block.getBlockPos(), block.getDirection())) {
				touch(minecraft, new Surface(block.getBlockPos(), block.getDirection()), hit.getLocation());
			} else {
				send();
				surface = null;
				line = new ArrayList<>();
			}
		}
		if (mode == Mode.DRAW && surface != null) {
			show(context, surface, new Stroke(line));
		}
		if (sent != null) {
			show(context, sent.surface(), sent.stroke());
		}
	}

	private static void show(LevelSubmitContext context, Surface on, Stroke ink) {
		Vec3 camera = context.levelState().cameraRenderState.pos;
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
			(pose, vertices) -> InkworkRenderer.ink(on, List.of(ink), camera, FRESH_INK, pose, vertices));
	}

	private static void touch(Minecraft minecraft, Surface touched, Vec3 at) {
		if (surface != null && !surface.isLevelWith(touched)) {
			send();
			surface = null;
			line = new ArrayList<>();
		}
		if (surface == null) {
			surface = touched;
			inkLeft = InkItems.inkWithin(minecraft.player);
		}
		Dot dot = surface.toDot(at);
		if (!line.isEmpty() && line.getLast().distanceTo(dot) < mode.step || line.size() >= InkworkReader.MOST_DOTS_READ / 2) {
			return;
		}
		line.add(dot);
		if (mode == Mode.DRAW && Surfaces.inkFor(new Stroke(line)) > inkLeft) {
			line.removeLast();
			minecraft.player.sendOverlayMessage(Component.translatable("inkmagic.pen.dry"));
		}
	}

	/** A line goes when it's finished. Rubbing goes every tick, and carries on from where it was. */
	private static void send() {
		if (surface == null || line.size() < (mode == Mode.DRAW ? 2 : 1)) {
			return;
		}
		PenStroke stroke = new PenStroke(surface, new Stroke(line), mode == Mode.RUB);
		ClientPlayNetworking.send(stroke);
		if (mode == Mode.DRAW) {
			sent = stroke;
			waited = 0;
		} else {
			line = new ArrayList<>(line.subList(line.size() - 1, line.size()));
		}
	}

	private static void lift() {
		send();
		mode = null;
		surface = null;
		line = new ArrayList<>();
	}
}
