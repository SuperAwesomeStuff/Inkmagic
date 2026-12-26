package com.superawesomestuff.inkmagic.mixin;

import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a player has done that hasn't made them hungry yet. */
@Mixin(FoodData.class)
public interface ExhaustionAccessor {
	@Accessor("exhaustionLevel")
	float inkmagic$getExhaustion();
}
