package com.superawesomestuff.inkmagic;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** What a server can turn off or limit. */
public final class Rules {
	public static final GameRule<Boolean> BLOCK_CHANGES = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.UPDATES).buildAndRegister(Inkmagic.id("spells_change_blocks"));
	public static final GameRule<Boolean> FORBIDDEN_MAGIC = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER).buildAndRegister(Inkmagic.id("forbidden_magic"));
	/** For each player, of the drawings on blocks that are loaded. */
	public static final GameRule<Integer> WORKING_DRAWINGS = GameRuleBuilder.forInteger(24).minValue(0).category(GameRuleCategory.PLAYER).buildAndRegister(Inkmagic.id("max_working_drawings"));

	private Rules() {
	}

	/** Loads this class, which registers them. */
	static void register() {
	}
}
