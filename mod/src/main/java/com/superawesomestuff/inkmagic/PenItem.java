package com.superawesomestuff.inkmagic;

import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Holds ink, shown as a bar. */
public class PenItem extends Item {
	private static final int INK_COLOUR = 0x5B4BD6;

	public PenItem(Properties properties) {
		super(properties);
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
