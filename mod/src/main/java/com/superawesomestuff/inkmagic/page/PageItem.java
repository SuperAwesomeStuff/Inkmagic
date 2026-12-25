package com.superawesomestuff.inkmagic.page;

import com.superawesomestuff.inkmagic.InkItems;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** With a pen in the other hand it opens for drawing. Alone, a drawn page casts its spell. */
public class PageItem extends Item {
	/** Set by the client, which is the only side with screens. */
	public static Consumer<ItemStack> openScreen = page -> {
	};

	public PageItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack page = player.getItemInHand(hand);
		if (Pages.drawingHand(player).isPresent()) {
			if (level.isClientSide()) {
				openScreen.accept(page);
			}
			return InteractionResult.SUCCESS;
		}
		if (!page.has(InkItems.DRAWING)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer caster) {
			Pages.finish(caster, page);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return stack.has(InkItems.DRAWING);
	}
}
