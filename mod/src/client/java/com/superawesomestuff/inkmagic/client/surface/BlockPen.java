package com.superawesomestuff.inkmagic.client.surface;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.surface.PenStroke;
import com.superawesomestuff.inkmagic.surface.ShowInkwork;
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
import net.minecraft.world.phys.EntityHitResult;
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
	/** A line goes in pieces, so that a player can walk along it and see the ring close while they draw. */
	private static final int TICKS_A_PIECE = 10;
	private static @Nullable Mode mode;
	private static @Nullable Surface surface;
	private static List<Dot> line = new ArrayList<>();
	/** Whether part of this line was sent before. */
	private static boolean continues;
	private static float inkLeft;
	private static long tick;
	/** Pieces shown until the server's drawing has them. */
	private static final List<Sent> SENT = new ArrayList<>();

	private record Sent(Surface surface, Stroke stroke, long tick) {
	}

	private BlockPen() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			tick++;
			SENT.removeIf(piece -> tick - piece.tick > MOST_TICKS_WAITED);
			if (mode != wanted(minecraft)) {
				lift();
			} else if (mode == Mode.RUB || tick % TICKS_A_PIECE == 0) {
				send();
			}
		});
		// Following the pen every frame instead of every tick keeps curves round.
		LevelRenderEvents.COLLECT_SUBMITS.register(BlockPen::follow);
	}

	public static void arrived(ShowInkwork drawing) {
		SENT.removeIf(piece -> {
			if (!piece.surface.isLevelWith(drawing.surface())) {
				return false;
			}
			Dot end = drawing.surface().toDot(piece.surface.toWorld(piece.stroke.dots().getLast()));
			return drawing.strokes().stream().flatMap(stroke -> stroke.dots().stream()).anyMatch(dot -> dot.distanceTo(end) < Mode.DRAW.step);
		});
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
			// The attack button is for the creature in front, and a new line doesn't start behind one.
			boolean creature = minecraft.hitResult instanceof EntityHitResult && (mode == Mode.RUB || surface == null);
			if (!creature && hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK && Surfaces.holdsInk(minecraft.level, block.getBlockPos(), block.getDirection())) {
				touch(minecraft, new Surface(block.getBlockPos(), block.getDirection()), hit.getLocation());
			} else {
				leave();
			}
		}
		if (mode == Mode.DRAW && surface != null) {
			show(context, surface, new Stroke(line));
		}
		SENT.forEach(piece -> show(context, piece.surface, piece.stroke));
	}

	private static void show(LevelSubmitContext context, Surface on, Stroke ink) {
		Vec3 camera = context.levelState().cameraRenderState.pos;
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
			(pose, vertices) -> InkworkRenderer.ink(on, List.of(ink), camera, FRESH_INK, pose, vertices));
	}

	private static void touch(Minecraft minecraft, Surface touched, Vec3 at) {
		if (surface != null && !surface.isLevelWith(touched)) {
			leave();
		}
		if (surface == null) {
			surface = touched;
			inkLeft = InkItems.inkWithin(minecraft.player);
		}
		Dot dot = surface.toDot(at);
		if (!line.isEmpty() && line.getLast().distanceTo(dot) < mode.step || line.size() >= PenStroke.MOST_DOTS) {
			return;
		}
		line.add(dot);
		if (mode == Mode.DRAW && Surfaces.inkFor(new Stroke(line)) > inkLeft) {
			line.removeLast();
			minecraft.player.sendOverlayMessage(Component.translatable("inkmagic.pen.dry"));
		}
	}

	/** Sends what was drawn or rubbed since the last time, and carries on from where that ended. */
	private static void send() {
		if (surface == null || line.size() < (mode == Mode.DRAW ? 2 : 1)) {
			return;
		}
		// A player who is kicked still holds the button for a moment.
		if (ClientPlayNetworking.canSend(PenStroke.TYPE)) {
			Stroke stroke = new Stroke(line);
			ClientPlayNetworking.send(new PenStroke(surface, stroke, mode == Mode.RUB ? PenStroke.Kind.RUB : continues ? PenStroke.Kind.CONTINUE : PenStroke.Kind.DRAW));
			if (mode == Mode.DRAW) {
				SENT.add(new Sent(surface, stroke, tick));
				inkLeft -= Surfaces.inkFor(stroke);
			}
		}
		continues = true;
		line = new ArrayList<>(line.subList(line.size() - 1, line.size()));
	}

	/** The end of a line, but maybe not of the movement. */
	private static void leave() {
		send();
		surface = null;
		line = new ArrayList<>();
		continues = false;
	}

	private static void lift() {
		leave();
		mode = null;
	}
}
