package com.superawesomestuff.inkmagic.copybook;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Shows the symbols its reader has found, and has a sheet to practise on. */
public class CopybookItem extends Item {
	/** Set by the client, which is the only side with screens. */
	public static Runnable openScreen = () -> {
	};

	public CopybookItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			openScreen.run();
		}
		return InteractionResult.SUCCESS;
	}
}
