package com.superawesomestuff.inkmagic.client.page;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Stroke;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/** All the ink on a page as one piece, because the game compares every piece with every other one. */
public record InkLines(Matrix3x2fc pose, List<Stroke> strokes, int left, int top, int size, int colour, ScreenRectangle bounds) implements GuiElementRenderState {
	public static final int INK = 0xFF2B2466;
	/** Solid, because lines overlap at their corners and would show there. */
	static final int FAINT = 0xFFCDBB8E;
	private static final float HALF_WIDTH = 0.006F;

	/** Dots go from 0 to {@link PageDrawing#SIZE}, across the whole square. */
	public static void draw(GuiGraphicsExtractor graphics, List<Stroke> strokes, int left, int top, int size, int colour) {
		if (!strokes.isEmpty()) {
			graphics.guiRenderState.addGuiElement(new InkLines(new Matrix3x2f(graphics.pose()), List.copyOf(strokes), left, top, size, colour, new ScreenRectangle(left, top, size, size)));
		}
	}

	@Override
	public GuiPipeline pipeline() {
		return GuiPipeline.DEFAULT;
	}

	@Override
	public TextureSetup textureSetup() {
		return TextureSetup.noTexture();
	}

	@Override
	public @Nullable ScreenRectangle scissorArea() {
		return this.bounds;
	}

	@Override
	public void buildVertices(VertexConsumer out) {
		float scale = (float) this.size / PageDrawing.SIZE, half = Math.max(0.5F, HALF_WIDTH * this.size);
		for (Stroke stroke : this.strokes) {
			for (int i = 1; i < stroke.dots().size(); i++) {
				Dot a = stroke.dots().get(i - 1), b = stroke.dots().get(i);
				float ax = this.left + a.x() * scale, ay = this.top + a.y() * scale, bx = this.left + b.x() * scale, by = this.top + b.y() * scale;
				float length = (float) Math.hypot(bx - ax, by - ay);
				if (length > 0) {
					// Reaching half a width past each end fills the corners between segments.
					float ux = (bx - ax) / length * half, uy = (by - ay) / length * half;
					this.vertex(out, ax - ux + uy, ay - uy - ux);
					this.vertex(out, ax - ux - uy, ay - uy + ux);
					this.vertex(out, bx + ux - uy, by + uy + ux);
					this.vertex(out, bx + ux + uy, by + uy - ux);
				}
			}
		}
	}

	private void vertex(VertexConsumer out, float x, float y) {
		out.addVertexWith2DPose(this.pose, x, y).setColor(this.colour);
	}
}
