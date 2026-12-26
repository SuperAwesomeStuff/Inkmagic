package com.superawesomestuff.inkmagic.client.surface;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.surface.InkworkEntity;
import com.superawesomestuff.inkmagic.surface.Surface;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

/** Ink on the side of blocks, a little above them so that it doesn't flicker. */
public class InkworkRenderer extends EntityRenderer<InkworkEntity, InkworkRenderer.State> {
	private static final float HALF_WIDTH = 0.02F, HALO_WIDTH = 0.08F;
	/** Far enough apart that they don't flicker. */
	private static final float HALO_HEIGHT = 0.002F, INK_HEIGHT = 0.005F;
	private static final int INK = 0x2B2466;

	static class State extends EntityRenderState {
		Surface surface;
		List<Stroke> strokes = List.of();
		int glow;
		float faded;
	}

	public InkworkRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(InkworkEntity inkwork, State state, float partialTick) {
		super.extractRenderState(inkwork, state, partialTick);
		state.surface = inkwork.surface();
		state.strokes = inkwork.strokes();
		state.glow = inkwork.glow();
		state.faded = inkwork.faded();
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector out, CameraRenderState camera) {
		if (!state.strokes.isEmpty()) {
			Vec3 at = new Vec3(state.x, state.y, state.z);
			int strength = Math.round(255 * (1 - 0.7F * state.faded));
			// Breathes slowly, so that a working spell can't be mistaken for bright ink.
			float breath = 0.5F + 0.5F * (float) Math.sin(state.ageInTicks * 0.15F);
			int colour = strength << 24 | (state.glow == 0 ? darkened(INK, state.lightCoords) : ARGB.linearLerp(0.2F + 0.3F * breath, state.glow, 0xFFFFFF) & 0xFFFFFF);
			out.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vertices) -> ink(state.surface, state.strokes, at, colour, pose, vertices));
			if (state.glow != 0) {
				halo(state.strokes, state.surface::toWorld, state.surface.out(), at, state.glow, Math.round(strength * (0.4F + 0.3F * breath)), 1, poseStack, out);
			}
		}
	}

	static void ink(Surface surface, List<Stroke> strokes, Vec3 from, int colour, PoseStack.Pose pose, VertexConsumer vertices) {
		strip(strokes, surface::toWorld, surface.out().scale(INK_HEIGHT).subtract(from), -HALF_WIDTH, colour, HALF_WIDTH, colour, pose, vertices);
	}

	/**
	 * Lines of light that aren't on a block.
	 *
	 * @param strokes in blocks
	 * @param strength from 0 to 1
	 * @param width 1 is a line on a block, and below 0 shows it from the other side
	 */
	public static void light(List<Stroke> strokes, Function<Dot, Vec3> place, Vec3 facing, Vec3 from, int glow, float strength, float width, PoseStack poseStack, SubmitNodeCollector out) {
		int alpha = Math.round(255 * strength), line = alpha << 24 | ARGB.linearLerp(0.5F, glow, 0xFFFFFF) & 0xFFFFFF;
		Vec3 lift = facing.scale(INK_HEIGHT).subtract(from);
		out.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vertices) -> strip(strokes, place, lift, -HALF_WIDTH * width, line, HALF_WIDTH * width, line, pose, vertices));
		halo(strokes, place, facing, from, glow, Math.round(0.7F * alpha), width, poseStack, out);
	}

	/** Beside the ink and not under it, because the game may draw either first and light on top would wash out the colour. */
	private static void halo(List<Stroke> strokes, Function<Dot, Vec3> place, Vec3 facing, Vec3 from, int edge, int alpha, float width, PoseStack poseStack, SubmitNodeCollector out) {
		int halo = alpha << 24 | edge;
		Vec3 lift = facing.scale(HALO_HEIGHT).subtract(from);
		out.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vertices) -> {
			strip(strokes, place, lift, -HALO_WIDTH * width, edge, -HALF_WIDTH * width, halo, pose, vertices);
			strip(strokes, place, lift, HALF_WIDTH * width, halo, HALO_WIDTH * width, edge, pose, vertices);
		});
	}

	/**
	 * One band along each stroke, from one distance beside the line to another. Its pieces share their corners, because pieces
	 * that overlap would flicker and shine twice as bright there.
	 */
	private static void strip(List<Stroke> strokes, Function<Dot, Vec3> place, Vec3 lift, float left, int leftColour, float right, int rightColour,
		PoseStack.Pose pose, VertexConsumer vertices) {
		for (Stroke stroke : strokes) {
			List<Dot> dots = stroke.dots();
			Vec3 lastLeft = null, lastRight = null;
			for (int i = 0; i < dots.size(); i++) {
				Dot at = dots.get(i), in = towards(dots.get(Math.max(i - 1, 0)), at), out = towards(at, dots.get(Math.min(i + 1, dots.size() - 1)));
				float x = in.x() + out.x(), y = in.y() + out.y(), length = (float) Math.hypot(x, y);
				if (length < 1e-3F) {
					continue; // Two dots in one place, or a line that turns straight back.
				}
				// Square to the turn, and longer in sharp corners so that the band stays as wide. Limited, or a tight one would grow a spike.
				float wide = 1 / Math.max(length / Math.max(length(in) + length(out), 1), 0.6F);
				Dot side = new Dot(-y / length * wide, x / length * wide);
				Vec3 nextLeft = place.apply(new Dot(at.x() + side.x() * left, at.y() + side.y() * left)).add(lift);
				Vec3 nextRight = place.apply(new Dot(at.x() + side.x() * right, at.y() + side.y() * right)).add(lift);
				if (lastLeft != null) {
					vertex(lastLeft, leftColour, pose, vertices);
					vertex(lastRight, rightColour, pose, vertices);
					vertex(nextRight, rightColour, pose, vertices);
					vertex(nextLeft, leftColour, pose, vertices);
				}
				lastLeft = nextLeft;
				lastRight = nextRight;
			}
		}
	}

	private static Dot towards(Dot a, Dot b) {
		float length = a.distanceTo(b);
		return length == 0 ? new Dot(0, 0) : new Dot((b.x() - a.x()) / length, (b.y() - a.y()) / length);
	}

	private static float length(Dot dot) {
		return (float) Math.hypot(dot.x(), dot.y());
	}

	private static void vertex(Vec3 at, int colour, PoseStack.Pose pose, VertexConsumer vertices) {
		vertices.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(colour);
	}

	/** This kind of quad ignores light, so ink would shine in the dark. */
	private static int darkened(int rgb, int light) {
		float bright = 0.25F + 0.75F * Math.max(light >> 4 & 15, light >> 20 & 15) / 15F;
		return Math.round((rgb >> 16 & 255) * bright) << 16 | Math.round((rgb >> 8 & 255) * bright) << 8 | Math.round((rgb & 255) * bright);
	}
}
