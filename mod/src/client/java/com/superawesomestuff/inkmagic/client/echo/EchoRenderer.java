package com.superawesomestuff.inkmagic.client.echo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.superawesomestuff.inkmagic.echo.EchoBlock;
import com.superawesomestuff.inkmagic.echo.EchoEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jspecify.annotations.Nullable;

/** The block that used to be there, see-through and in the colour of old paper. */
public class EchoRenderer implements BlockEntityRenderer<EchoEntity, EchoRenderer.State> {
	private static final int OLD_PAPER = 0xF2D9A6;
	private static final float SOLID = 0.6F, FAINTEST = 0.15F;

	public static class State extends BlockEntityRenderState {
		/** With their colours, one for each. */
		final List<BakedQuad> quads = new ArrayList<>();
		final List<Integer> colours = new ArrayList<>();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(EchoEntity echo, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(echo, state, partialTick, camera, breaking);
		state.quads.clear();
		state.colours.clear();
		if (!(echo.getLevel() instanceof ClientLevel level)) {
			return;
		}
		BlockPos pos = echo.getBlockPos();
		BlockState past = echo.past();
		float strength = SOLID;
		if (echo.getBlockState().getValue(EchoBlock.FADING)) {
			strength = FAINTEST + (SOLID - FAINTEST) * (0.5F + 0.5F * (float) Math.cos((level.getGameTime() + partialTick) * 0.6));
		}
		List<BlockStateModelPart> parts = new ArrayList<>();
		Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(past).collectParts(RandomSource.create(past.getSeed(pos)), parts);
		for (BlockStateModelPart part : parts) {
			for (Direction side : Direction.values()) {
				// Without this, the sides between two echoes would show through both.
				BlockPos beside = pos.relative(side);
				if (!(level.getBlockEntity(beside) instanceof EchoEntity other) || !Shapes.blockOccludes(past.getShape(level, pos), other.past().getShape(level, beside), side)) {
					add(part.getQuads(side), level, pos, past, strength, state);
				}
			}
			add(part.getQuads(null), level, pos, past, strength, state);
		}
	}

	private static void add(List<BakedQuad> quads, ClientLevel level, BlockPos pos, BlockState past, float strength, State state) {
		for (BakedQuad quad : quads) {
			int colour = ARGB.color(Math.round(255 * strength), OLD_PAPER);
			BlockTintSource tint = quad.materialInfo().tintIndex() < 0 ? null : Minecraft.getInstance().getBlockColors().getTintSource(past, quad.materialInfo().tintIndex());
			if (tint != null) {
				colour = ARGB.multiply(colour, ARGB.opaque(tint.colorInWorld(past, level, pos)));
			}
			state.quads.add(quad);
			state.colours.add(ARGB.scaleRGB(colour, level.cardinalLighting().byFace(quad.direction())));
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector out, CameraRenderState camera) {
		if (state.quads.isEmpty()) {
			return;
		}
		List<BakedQuad> quads = List.copyOf(state.quads);
		List<Integer> colours = List.copyOf(state.colours);
		int light = state.lightCoords;
		out.submitCustomGeometry(poseStack, Sheets.translucentBlockItemSheet(), (pose, vertices) -> draw(quads, colours, light, pose, vertices));
	}

	private static void draw(List<BakedQuad> quads, List<Integer> colours, int light, PoseStack.Pose pose, VertexConsumer vertices) {
		QuadInstance instance = new QuadInstance();
		instance.setLightCoords(light);
		instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
		for (int i = 0; i < quads.size(); i++) {
			instance.setColor(colours.get(i));
			vertices.putBakedQuad(pose, quads.get(i), instance);
		}
	}
}
