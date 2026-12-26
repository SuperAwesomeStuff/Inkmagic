package com.superawesomestuff.inkmagic;

import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** Holds ink, shown as a bar. */
public class PenItem extends Item {
	private static final int INK_COLOUR = 0x5B4BD6;

	public PenItem(Properties properties) {
		super(properties);
	}

	/** Drawing on a block happens in {@code BlockPen}. This keeps the other hand's item from being used on it too. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		boolean draws = context.getPlayer() != null && Surfaces.holdsPen(context.getPlayer()) && Pages.drawingHand(context.getPlayer()).isEmpty();
		return draws ? InteractionResult.CONSUME : InteractionResult.PASS;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Mth.ceil(13 * stack.getOrDefault(InkItems.INK, 0F) / InkItems.FULL_PEN);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return INK_COLOUR;
	}
}
