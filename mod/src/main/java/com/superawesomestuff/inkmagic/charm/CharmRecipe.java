package com.superawesomestuff.inkmagic.charm;

import com.mojang.serialization.MapCodec;
import com.superawesomestuff.inkmagic.InkItems;
import java.util.Arrays;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Sews a drawn page onto an item with string. A new page replaces the old one. */
public class CharmRecipe extends CustomRecipe {
	private static final CharmRecipe ONLY = new CharmRecipe();
	public static final RecipeSerializer<CharmRecipe> SERIALIZER = new RecipeSerializer<>(MapCodec.unit(ONLY), StreamCodec.unit(ONLY));

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return input.ingredientCount() == 3 && input.items().stream().anyMatch(stack -> stack.is(Items.STRING)) && !this.assemble(input).isEmpty();
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		ItemStack page = ItemStack.EMPTY, item = ItemStack.EMPTY;
		for (ItemStack stack : input.items()) {
			if (stack.has(InkItems.DRAWING)) {
				page = stack;
			} else if (Arrays.stream(Job.values()).anyMatch(job -> job.suits(stack))) {
				item = stack;
			}
		}
		if (page.isEmpty() || item.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack charmed = item.copyWithCount(1);
		charmed.set(InkItems.CHARM, new Charm(page.get(InkItems.DRAWING), 0));
		return charmed;
	}

	@Override
	public RecipeSerializer<CharmRecipe> getSerializer() {
		return SERIALIZER;
	}
}
