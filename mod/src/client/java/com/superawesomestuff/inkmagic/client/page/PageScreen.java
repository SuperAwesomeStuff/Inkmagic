package com.superawesomestuff.inkmagic.client.page;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.page.SavePage;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Drawing on a page with real ink. */
public class PageScreen extends Screen {
	/** Too little for a line you can see. */
	private static final float DRY = 0.02F;

	private final PageDrawing before;
	private final float ink;
	private final Sheet sheet;

	public PageScreen(ItemStack page, Player player) {
		super(Component.translatable("inkmagic.page.title"));
		this.before = page.getOrDefault(InkItems.DRAWING, PageDrawing.BLANK);
		this.ink = InkItems.inkWithin(player);
		this.sheet = new Sheet(this.before.strokes(), more -> this.inkLeft() > more);
	}

	@Override
	protected void init() {
		int size = this.size(), middle = this.width / 2, below = 10 + size + 8;
		this.sheet.place((this.width - size) / 2, 10, size);
		this.addRenderableWidget(Button.builder(Component.translatable("inkmagic.page.undo"), button -> this.sheet.undo()).bounds(middle - 104, below, 100, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.onClose()).bounds(middle + 4, below, 100, 20).build());
	}

	private int size() {
		return Math.min(this.width - 20, this.height - 50);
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

	/** Also runs when something else takes the screen's place, such as a screen that the server opens. */
	@Override
	public void removed() {
		PageDrawing drawn = this.drawn();
		if (!drawn.strokes().equals(this.before.strokes()) && ClientPlayNetworking.canSend(SavePage.TYPE)) {
			ClientPlayNetworking.send(new SavePage(drawn));
		}
		super.removed();
	}

	private PageDrawing drawn() {
		return new PageDrawing(InkworkReader.VERSION, this.sheet.strokes());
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
		this.sheet.draw(graphics, List.of());
		if (this.ink < Float.MAX_VALUE) {
			float left = this.inkLeft();
			Component text = left < DRY ? Component.translatable("inkmagic.pen.dry") : Component.translatable("inkmagic.page.ink", Math.round(100 * left / InkItems.FULL_PEN));
			graphics.centeredText(this.font, text, this.width / 2, 10 + this.size() - 12, left < DRY ? 0xFFB02020 : 0xFF6B5B3A);
		}
	}
}
