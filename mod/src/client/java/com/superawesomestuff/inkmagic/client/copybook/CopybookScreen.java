package com.superawesomestuff.inkmagic.client.copybook;

import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.client.page.InkLines;
import com.superawesomestuff.inkmagic.client.page.Sheet;
import com.superawesomestuff.inkmagic.copybook.Copybook;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Forbidden;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** The symbols a player has found on the left, a sheet to practise on in the middle, and what it says on the right. */
public class CopybookScreen extends Screen {
	private static final int CELL = 20, GAP = 10, TOP = 12, MOST_TEXT = 190, TEXT = 0xFFE8E0CC, SHADE = 0xB01A1510, BETWEEN_LINES = 5, TITLE = 0xFFFFD37A;

	/** Small windows and long remarks shrink the text rather than losing its end. */
	private static final float SMALLEST = 0.5F;

	private final Set<Symbol> found;
	/** Practice ink is free, and nothing on this sheet leaves the player's own game. */
	private final Sheet sheet = new Sheet(List.of(), more -> true);
	private @Nullable Symbol chosen;
	private boolean guided = true, reading;
	private List<Stroke> read = List.of();
	private List<Component> remarks = List.of();
	private int textLeft, textWidth, sheetLeft, sheetSize;

	public CopybookScreen(Player reader) {
		super(Component.translatable("item.inkmagic.copybook"));
		this.found = Copybook.foundBy(reader);
	}

	@Override
	protected void init() {
		int cells = 2 * CELL + 2, size = Math.min(this.height - TOP - 32, this.width - cells - 4 * GAP - 100);
		this.textWidth = Math.min(MOST_TEXT, this.width - cells - size - 4 * GAP);
		int left = (this.width - cells - size - this.textWidth - 2 * GAP) / 2, sheetLeft = left + cells + GAP;
		this.textLeft = sheetLeft + size + GAP;
		this.sheet.place(sheetLeft, TOP, size);
		this.sheetLeft = sheetLeft;
		this.sheetSize = size;
		int hearts = 0, marks = 0, forbidden = 0;
		for (Symbol symbol : Symbol.values()) {
			if (!Forbidden.HEARTS.contains(symbol)) {
				boolean heart = symbol.kind == Symbol.Kind.HEART;
				this.addRenderableWidget(new Cell(symbol, left + (heart ? 0 : CELL + 2), TOP + (heart ? hearts++ : marks++) * (CELL + 2)));
			} else if (this.found.contains(symbol)) {
				// Not even a question mark before that: nobody speaks of these.
				this.addRenderableWidget(new Cell(symbol, left + forbidden % 2 * (CELL + 2), TOP + (8 + forbidden / 2) * (CELL + 2) + 4));
				forbidden++;
			}
		}
		// The guide button has the longest label.
		int below = TOP + size + 6, third = (size - 8) * 3 / 10;
		this.addRenderableWidget(Button.builder(Component.translatable("inkmagic.page.undo"), button -> this.sheet.undo()).bounds(sheetLeft, below, third, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("inkmagic.copybook.clear"), button -> this.sheet.clear()).bounds(sheetLeft + third + 4, below, third, 20).build());
		this.addRenderableWidget(Button.builder(this.guideLabel(), button -> {
			this.guided = !this.guided;
			button.setMessage(this.guideLabel());
		}).bounds(sheetLeft + 2 * (third + 4), below, size - 2 * (third + 4), 20).build());
	}

	public int sheetSize() {
		return this.sheetSize;
	}

	public double sheetMiddleX() {
		return this.sheetLeft + this.sheetSize / 2.0;
	}

	public double sheetMiddleY() {
		return TOP + this.sheetSize / 2.0;
	}

	private Component guideLabel() {
		return Component.translatable(this.guided ? "inkmagic.copybook.guide.on" : "inkmagic.copybook.guide.off");
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return super.mouseClicked(event, doubleClick) || this.sheet.clicked(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return this.sheet.dragged(event) || super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		this.sheet.lift();
		return super.mouseReleased(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Reads the sheet again whenever it has changed, one reading at a time because a full one can take half a second. */
	@Override
	public void tick() {
		List<Stroke> strokes = this.sheet.strokes();
		if (this.reading || this.sheet.isDrawing() || strokes.equals(this.read)) {
			return;
		}
		this.reading = true;
		CompletableFuture.supplyAsync(() -> InkworkReader.read(strokes), Util.backgroundExecutor()).whenCompleteAsync((inkworks, error) -> {
			this.reading = false;
			this.read = strokes;
			if (error != null) {
				Inkmagic.LOGGER.error("Couldn't read a practice sheet", error);
			} else {
				this.remarks = strokes.isEmpty() ? List.of() : Remarks.on(inkworks, this.found);
			}
		}, this.minecraft);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		this.sheet.draw(graphics, this.guided ? this.guide() : List.of());
		graphics.fill(this.textLeft - GAP / 2, TOP - GAP / 2, this.textLeft + this.textWidth + GAP / 2, this.height - GAP / 2, SHADE);
		List<Line> lines = this.lines();
		int room = this.height - TOP - GAP;
		float scale = 1;
		while (scale > SMALLEST && this.height(lines, scale) > room) {
			scale -= 0.25F;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.textLeft, TOP);
		graphics.pose().scale(scale);
		int y = 0, width = Math.round(this.textWidth / scale);
		for (Line line : lines) {
			graphics.textWithWordWrap(this.font, line.text, 0, y, width, line.colour);
			y += this.font.wordWrapHeight(line.text, width) + BETWEEN_LINES;
		}
		graphics.pose().popMatrix();
	}

	private record Line(Component text, int colour) {
	}

	private List<Line> lines() {
		List<Line> lines = new ArrayList<>();
		if (this.chosen == null) {
			lines.add(new Line(this.title, TITLE));
			if (this.remarks.isEmpty()) {
				lines.add(new Line(Component.translatable("inkmagic.copybook.start"), TEXT));
			}
		} else {
			boolean known = this.found.contains(this.chosen);
			lines.add(new Line(known ? Copybook.name(this.chosen) : Component.translatable("inkmagic.copybook.unknown"), TITLE));
			lines.add(new Line(known ? Copybook.meaning(this.chosen) : Component.translatable("inkmagic.copybook.unknown.hint"), TEXT));
		}
		this.remarks.forEach(remark -> lines.add(new Line(remark, TEXT)));
		return lines;
	}

	private float height(List<Line> lines, float scale) {
		return scale * lines.stream().mapToInt(line -> this.font.wordWrapHeight(line.text, Math.round(this.textWidth / scale)) + BETWEEN_LINES).sum();
	}

	/** A ring with the chosen symbol where it belongs: a heart in the middle, and a mark above it that points out. */
	private List<Stroke> guide() {
		float middle = PageDrawing.SIZE / 2F, radius = PageDrawing.SIZE * 0.42F;
		List<Dot> ring = new ArrayList<>();
		for (int i = 0; i <= 72; i++) {
			double angle = Math.TAU * i / 72;
			ring.add(new Dot(middle + radius * (float) Math.cos(angle), middle + radius * (float) Math.sin(angle)));
		}
		List<Stroke> guide = new ArrayList<>(List.of(new Stroke(ring)));
		if (this.chosen != null && this.found.contains(this.chosen)) {
			boolean heart = this.chosen.kind == Symbol.Kind.HEART;
			guide.addAll(placed(this.chosen, middle, heart ? middle : middle - 0.68F * radius, (heart ? 0.5F : 0.35F) * radius));
		}
		return guide;
	}

	private static List<Stroke> placed(Symbol symbol, float x, float y, float size) {
		return symbol.shape.stream().map(stroke -> new Stroke(stroke.dots().stream().map(dot -> new Dot(x + dot.x() * size / 24, y + dot.y() * size / 24)).toList())).toList();
	}

	/** One symbol to choose, or a question mark. */
	private class Cell extends Button {
		private final Symbol symbol;

		Cell(Symbol symbol, int x, int y) {
			super(x, y, CELL, CELL, CopybookScreen.this.found.contains(symbol) ? Copybook.name(symbol) : Component.translatable("inkmagic.copybook.unknown"),
				button -> CopybookScreen.this.chosen = CopybookScreen.this.chosen == symbol ? null : symbol, DEFAULT_NARRATION);
			this.symbol = symbol;
			this.setTooltip(Tooltip.create(this.getMessage()));
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor graphics) {
			boolean chosen = CopybookScreen.this.chosen == this.symbol, known = CopybookScreen.this.found.contains(this.symbol);
			int edge = chosen ? 0xFFFFD37A : this.isHighlighted() ? 0xFFFFFFFF : 0xFF6B5B3A;
			graphics.fill(this.getX(), this.getY(), this.getX() + CELL, this.getY() + CELL, edge);
			graphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + CELL - 1, this.getY() + CELL - 1, known ? 0xFFF3E6C4 : 0xFF8C7F62);
			if (known) {
				InkLines.draw(graphics, placed(this.symbol, PageDrawing.SIZE / 2F, PageDrawing.SIZE / 2F, PageDrawing.SIZE * 0.75F), this.getX(), this.getY(), CELL, InkLines.INK);
			} else {
				graphics.centeredText(CopybookScreen.this.font, "?", this.getX() + CELL / 2, this.getY() + 6, 0xFFF3E6C4);
			}
		}
	}
}
