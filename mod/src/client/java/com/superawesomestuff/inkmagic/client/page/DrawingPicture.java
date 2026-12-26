package com.superawesomestuff.inkmagic.client.page;

import com.superawesomestuff.inkmagic.page.PageDrawing;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

/** The drawing on a page or a charm, on a small sheet in its tooltip. */
public record DrawingPicture(PageDrawing drawing) implements ClientTooltipComponent {
	private static final int SIZE = 64, BELOW = 3;

	@Override
	public int getWidth(Font font) {
		return SIZE;
	}

	@Override
	public int getHeight(Font font) {
		return SIZE + BELOW;
	}

	@Override
	public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
		Sheet.paper(graphics, x, y, SIZE);
		InkLines.draw(graphics, this.drawing.strokes(), x, y, SIZE, InkLines.INK);
	}
}
