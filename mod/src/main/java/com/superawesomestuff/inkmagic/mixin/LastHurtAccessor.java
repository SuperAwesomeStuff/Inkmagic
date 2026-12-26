package com.superawesomestuff.inkmagic.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The strength of the last hit, which the pause after a hit compares the next one with. */
@Mixin(LivingEntity.class)
public interface LastHurtAccessor {
	@Accessor("lastHurt")
	float inkmagic$getLastHurt();

	@Accessor("lastHurt")
	void inkmagic$setLastHurt(float lastHurt);
}
