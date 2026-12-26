package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.Rules;
import com.superawesomestuff.inkmagic.copybook.Trials;
import com.superawesomestuff.inkmagic.reading.Symbol;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;

/** Hearts that work on what magic shouldn't touch. They're found in dangerous places, always cost the caster, and a game rule turns them off. */
public final class Forbidden {
	public static final Set<Symbol> HEARTS = EnumSet.of(Symbol.MARROW);
	/** Health for each creature at a power of 1: once from a page, and each half second from a drawing that keeps working. */
	private static final float LIFE = 5, STEADY_LIFE = 1;
	private static final float LEAST_HEALTH = 1;

	private Forbidden() {
	}

	/** The spell without what isn't allowed here, and says so to the caster. */
	static Spell allowed(Spell spell, Origin origin, boolean loud) {
		if (spell.hearts().stream().noneMatch(HEARTS::contains) || origin.level().getGameRules().get(Rules.FORBIDDEN_MAGIC)) {
			return spell;
		}
		if (loud && origin.caster() != null) {
			origin.caster().sendOverlayMessage(Component.translatable("inkmagic.forbidden.refused"));
		}
		return new Spell(spell.hearts().stream().filter(heart -> !HEARTS.contains(heart)).toList(), spell.marks(), spell.power(), spell.steadiness(), spell.seconds(), spell.leanX(), spell.leanY());
	}

	static void work(Spell spell, Origin origin, Reach reach) {
		if (spell.hearts().contains(Symbol.MARROW) && origin.caster() != null) {
			moveLife(spell, origin, origin.caster(), reach);
		}
	}

	/**
	 * Gives the caster's own health to living creatures, one for one, so that two players can't heal each other for nothing. A
	 * harsh spell wounds them instead, for half as much of the caster's.
	 */
	private static void moveLife(Spell spell, Origin origin, ServerPlayer caster, Reach reach) {
		boolean harsh = spell.amount(Symbol.HUSH) < 0;
		float most = (origin.held() ? LIFE : STEADY_LIFE) * spell.power(), price = harsh ? 0.5F : 1;
		// Healing asks nobody's leave. Wounding goes by the same rules as any harm.
		List<LivingEntity> living = origin.level().getEntitiesOfClass(LivingEntity.class, reach.box(), entity -> entity != caster && entity.isAlive() && !entity.isSpectator()
			&& !(entity instanceof ArmorStand) && !entity.is(EntityTypeTags.UNDEAD) && reach.contains(entity.getBoundingBox().getCenter()) && (!harsh || Casting.canTouch(origin, entity)));
		for (LivingEntity entity : living) {
			float left = caster.hasInfiniteMaterials() ? Float.MAX_VALUE : caster.getHealth() - LEAST_HEALTH;
			float amount = Math.min(Math.min(most, left / price), harsh ? Float.MAX_VALUE : entity.getMaxHealth() - entity.getHealth());
			if (amount <= 0) {
				continue;
			}
			if (harsh) {
				if (!entity.hurtServer(origin.level(), Substance.MARROW.harm(origin.level().damageSources(), caster), amount)) {
					continue;
				}
				if (!entity.isAlive()) {
					Trials.struck(caster, entity);
				}
			} else {
				entity.heal(amount);
			}
			origin.level().sendParticles(harsh ? ParticleTypes.DAMAGE_INDICATOR : ParticleTypes.HEART, entity.getX(), entity.getY(0.8), entity.getZ(), 3, 0.3, 0.3, 0.3, 0.05);
			if (!caster.hasInfiniteMaterials()) {
				// Straight from their health: armour and golden apples don't pay for it.
				caster.setHealth(caster.getHealth() - amount * price);
				origin.level().broadcastDamageEvent(caster, origin.level().damageSources().magic());
			}
		}
	}
}
