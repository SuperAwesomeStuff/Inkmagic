package com.superawesomestuff.inkmagic.client.page;

import com.mojang.blaze3d.platform.InputConstants;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoublePredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

/** Paper on a screen: left button draws and right button rubs out whole strokes. */
public final class Sheet {
	private static final Identifier PAPER = Inkmagic.id("textures/gui/page.png");
	/** Closer dots than this, in page units, add nothing to the line. */
	private static final float STEP = PageDrawing.SIZE / 160F;
	private static final float RUBBER = PageDrawing.SIZE / 40F;
	/** How much line makes a sound. */
	private static final float SCRATCH = PageDrawing.SIZE / 5F;

	private final List<Stroke> strokes;
	private final DoublePredicate hasInk;
	private List<Dot> drawing;
	private int left, top, size;
	/** How much line was drawn since the pen last scratched. */
	private float unheard = SCRATCH;

	/** @param hasInk whether there's enough for that much more line, in page widths */
	public Sheet(List<Stroke> strokes, DoublePredicate hasInk) {
		this.strokes = new ArrayList<>(strokes);
		this.hasInk = hasInk;
	}

	public void place(int left, int top, int size) {
		this.left = left;
		this.top = top;
		this.size = size;
	}

	/** With the line being drawn, unless it's only a click so far. */
	public List<Stroke> strokes() {
		List<Stroke> ink = new ArrayList<>(this.strokes);
		if (this.drawing != null && this.drawing.size() > 1) {
			ink.add(new Stroke(this.drawing));
		}
		return ink;
	}

	public boolean isDrawing() {
		return this.drawing != null;
	}

	public void undo() {
		if (!this.strokes.isEmpty()) {
			this.strokes.removeLast();
		}
	}

	public void clear() {
		this.strokes.clear();
	}

	/** Rounded as it will be sent, so that the server measures the same line and asks for the same ink. */
	private Dot onPage(double x, double y) {
		return new Dot(Math.round(Math.clamp((x - this.left) / this.size, 0, 1) * PageDrawing.SIZE), Math.round(Math.clamp((y - this.top) / this.size, 0, 1) * PageDrawing.SIZE));
	}

	public boolean clicked(MouseButtonEvent event) {
		if (event.x() < this.left || event.x() >= this.left + this.size || event.y() < this.top || event.y() >= this.top + this.size) {
			return false;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.strokes.size() < InkworkReader.MOST_STROKES_READ) {
			this.drawing = new ArrayList<>(List.of(this.onPage(event.x(), event.y())));
		} else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			this.rub(event);
		}
		return true;
	}

	public boolean dragged(MouseButtonEvent event) {
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			this.rub(event);
			return true;
		}
		if (this.drawing == null) {
			return false;
		}
		Dot dot = this.onPage(event.x(), event.y());
		float more = this.drawing.getLast().distanceTo(dot);
		if (more >= STEP && this.hasInk.test(more / PageDrawing.SIZE) && this.drawing.size() + this.strokes.stream().mapToInt(stroke -> stroke.dots().size()).sum() < InkworkReader.MOST_DOTS_READ) {
			this.drawing.add(dot);
			this.unheard += more;
			if (this.unheard >= SCRATCH) {
				this.unheard = 0;
				Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.BRUSH_GENERIC), 1.7F, 0.15F));
			}
		}
		return true;
	}

	public void lift() {
		List<Stroke> ink = this.strokes();
		this.strokes.clear();
		this.strokes.addAll(ink);
		this.drawing = null;
	}

	private void rub(MouseButtonEvent event) {
		Dot at = this.onPage(event.x(), event.y());
		this.strokes.removeIf(stroke -> stroke.dots().stream().anyMatch(dot -> dot.distanceTo(at) < RUBBER));
	}

	static void paper(GuiGraphicsExtractor graphics, int left, int top, int size) {
		graphics.blit(GuiPipeline.TEXTURED, PAPER, left, top, 0, 0, size, size, size, size);
	}

	/** @param guide lines to trace, drawn faintly under the ink */
	public void draw(GuiGraphicsExtractor graphics, List<Stroke> guide) {
		paper(graphics, this.left, this.top, this.size);
		InkLines.draw(graphics, guide, this.left, this.top, this.size, InkLines.FAINT);
		InkLines.draw(graphics, this.strokes(), this.left, this.top, this.size, InkLines.INK);
	}
}
