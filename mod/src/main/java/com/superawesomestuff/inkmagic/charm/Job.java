package com.superawesomestuff.inkmagic.charm;

import com.superawesomestuff.inkmagic.Inkmagic;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What an item does that sets off the charm on it. An item can have several, such as an axe. */
public enum Job {
	/** Boots, when the wearer jumps in mid-air. */
	JUMP,
	/** Tools, when they break a block. */
	BREAK,
	/** Weapons, when they hit a creature. */
	HIT,
	/** Shields, when they stop a blow. */
	BLOCK;

	private final TagKey<Item> items = TagKey.create(Registries.ITEM, Inkmagic.id("charm/" + this.name().toLowerCase(Locale.ROOT)));

	public boolean suits(ItemStack stack) {
		return stack.is(this.items);
	}

	public String translationKey() {
		return "inkmagic.charm." + this.name().toLowerCase(Locale.ROOT);
	}
}
