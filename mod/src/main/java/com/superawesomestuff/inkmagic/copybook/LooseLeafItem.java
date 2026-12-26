package com.superawesomestuff.inkmagic.copybook;

import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Forbidden;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Teaches a symbol its reader hasn't found yet, so that no leaf is ever a repeat. */
public class LooseLeafItem extends Item {
	private final boolean forbidden;

	public LooseLeafItem(Properties properties, boolean forbidden) {
		super(properties);
		this.forbidden = forbidden;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer reader) {
			if (this.forbidden && Forbidden.refuses(reader.level(), Forbidden.HEARTS)) {
				reader.sendOverlayMessage(Forbidden.refusal());
				return InteractionResult.FAIL;
			}
			List<Symbol> left = new ArrayList<>(List.of(Symbol.values()));
			left.removeAll(Copybook.foundBy(reader));
			left.removeIf(symbol -> Forbidden.HEARTS.contains(symbol) != this.forbidden);
			if (left.isEmpty()) {
				reader.sendOverlayMessage(Component.translatable("inkmagic.copybook.full"));
				return InteractionResult.FAIL;
			}
			Copybook.learn(reader, List.of(Util.getRandom(left, reader.getRandom())));
			reader.getItemInHand(hand).consume(1, reader);
		}
		return InteractionResult.SUCCESS;
	}
}
