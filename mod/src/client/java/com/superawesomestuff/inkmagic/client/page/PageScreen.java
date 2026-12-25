package com.superawesomestuff.inkmagic.client.page;

import com.mojang.blaze3d.platform.InputConstants;
import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.page.SavePage;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Drawing on a page: left button draws and right button rubs out whole strokes. */
public class PageScreen extends Screen {
	private static final Identifier PAPER = Inkmagic.id("textures/gui/page.png");
	/** Closer dots than this, in page units, add nothing to the line. */
	private static final float STEP = PageDrawing.SIZE / 160F;
	private static final float RUBBER = PageDrawing.SIZE / 40F;

	/** Too little for a line you can see. */
	private static final float DRY = 0.02F;

	private final List<Stroke> strokes;
	private final PageDrawing before;
	private final float ink;
	private List<Dot> drawing;
	private int left, top, size;

	public PageScreen(ItemStack page, Player player) {
		super(Component.translatable("inkmagic.page.title"));
		this.before = page.getOrDefault(InkItems.DRAWING, PageDrawing.BLANK);
		this.strokes = new ArrayList<>(this.before.strokes());
		this.ink = InkItems.inkWithin(player);
	}

	@Override
	protected void init() {
		this.size = Math.min(this.width - 20, this.height - 50);
		this.left = (this.width - this.size) / 2;
		this.top = 10;
		int middle = this.width / 2, below = this.top + this.size + 8;
		this.addRenderableWidget(Button.builder(Component.translatable("inkmagic.page.undo"), button -> this.undo()).bounds(middle - 104, below, 100, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.onClose()).bounds(middle + 4, below, 100, 20).build());
	}

	private void undo() {
		if (!this.strokes.isEmpty()) {
			this.strokes.removeLast();
		}
	}

	/** Rounded as it will be sent, so that the server measures the same line and asks for the same ink. */
	private Dot onPage(double x, double y) {
		return new Dot(Math.round(Math.clamp((x - this.left) / this.size, 0, 1) * PageDrawing.SIZE), Math.round(Math.clamp((y - this.top) / this.size, 0, 1) * PageDrawing.SIZE));
	}

	private boolean isOnPage(double x, double y) {
		return x >= this.left && x < this.left + this.size && y >= this.top && y < this.top + this.size;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (!this.isOnPage(event.x(), event.y())) {
			return false;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.strokes.size() < InkworkReader.MOST_STROKES_READ) {
			this.drawing = new ArrayList<>(List.of(this.onPage(event.x(), event.y())));
		} else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			this.rub(event);
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			this.rub(event);
			return true;
		}
		if (this.drawing == null) {
			return super.mouseDragged(event, dx, dy);
		}
		Dot dot = this.onPage(event.x(), event.y());
		if (this.drawing.getLast().distanceTo(dot) >= STEP && this.inkLeft() > this.drawing.getLast().distanceTo(dot) / PageDrawing.SIZE && this.dots() < InkworkReader.MOST_DOTS_READ) {
			this.drawing.add(dot);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		this.lift();
		return super.mouseReleased(event);
	}

	/** Keeps the line being drawn, unless it was only a click. */
	private void lift() {
		if (this.drawing != null && this.drawing.size() > 1) {
			this.strokes.add(new Stroke(this.drawing));
		}
		this.drawing = null;
	}

	private int dots() {
		return this.drawing.size() + this.strokes.stream().mapToInt(stroke -> stroke.dots().size()).sum();
	}

	private void rub(MouseButtonEvent event) {
		Dot at = this.onPage(event.x(), event.y());
		this.strokes.removeIf(stroke -> stroke.dots().stream().anyMatch(dot -> dot.distanceTo(at) < RUBBER));
	}

	/** Also runs when something else takes the screen's place, such as a screen that the server opens. */
	@Override
	public void removed() {
		this.lift();
		if (!this.strokes.equals(this.before.strokes()) && ClientPlayNetworking.canSend(SavePage.TYPE)) {
			ClientPlayNetworking.send(new SavePage(this.drawn()));
		}
		super.removed();
	}

	private PageDrawing drawn() {
		List<Stroke> ink = new ArrayList<>(this.strokes);
		if (this.drawing != null && this.drawing.size() > 1) {
			ink.add(new Stroke(this.drawing));
		}
		return new PageDrawing(InkworkReader.VERSION, ink);
	}

	/** In page widths. */
	private float inkLeft() {
		return this.ink + this.before.inkUsed() - this.drawn().inkUsed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		graphics.blit(GuiPipeline.TEXTURED, PAPER, this.left, this.top, 0, 0, this.size, this.size, this.size, this.size);
		InkLines.draw(graphics, this.drawn().strokes(), this.left, this.top, this.size);
		if (this.ink < Float.MAX_VALUE) {
			float left = this.inkLeft();
			Component text = left < DRY ? Component.translatable("inkmagic.pen.dry") : Component.translatable("inkmagic.page.ink", Math.round(100 * left / InkItems.FULL_PEN));
			graphics.centeredText(this.font, text, this.width / 2, this.top + this.size - 12, left < DRY ? 0xFFB02020 : 0xFF6B5B3A);
		}
	}
}
