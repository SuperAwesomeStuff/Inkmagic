package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.Rules;
import com.superawesomestuff.inkmagic.copybook.Trials;
import com.superawesomestuff.inkmagic.reading.Symbol;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Entity;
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

	/** Whether these hearts can do nothing at all here, because a game rule turns every one of them off. */
	public static boolean refuses(ServerLevel level, Collection<Symbol> hearts) {
		return !hearts.isEmpty() && HEARTS.containsAll(hearts) && !level.getGameRules().get(Rules.FORBIDDEN_MAGIC);
	}

	public static Component refusal() {
		return Component.translatable("inkmagic.forbidden.refused");
	}

	/** The spell without what isn't allowed here. */
	static Spell allowed(Spell spell, ServerLevel level) {
		if (Collections.disjoint(spell.hearts(), HEARTS) || level.getGameRules().get(Rules.FORBIDDEN_MAGIC)) {
			return spell;
		}
		return new Spell(spell.hearts().stream().filter(heart -> !HEARTS.contains(heart)).toList(), spell.marks(), spell.power(), spell.steadiness(), spell.seconds(), spell.leanX(), spell.leanY());
	}

	/** @param hurt what the other hearts of this casting have hurt already */
	static void work(Spell spell, Origin origin, Reach reach, Set<Entity> hurt) {
		ServerPlayer caster = origin.caster();
		if (spell.hearts().contains(Symbol.MARROW) && caster != null && caster.isAlive() && !caster.isSpectator()) {
			moveLife(spell, origin, caster, reach, hurt);
		}
	}

	/**
	 * Gives the caster's own health to living creatures, one for one, so that two players can't heal each other for nothing. A
	 * harsh spell wounds them instead, for half as much of the caster's.
	 */
	private static void moveLife(Spell spell, Origin origin, ServerPlayer caster, Reach reach, Set<Entity> hurt) {
		boolean harsh = spell.amount(Symbol.HUSH) < 0;
		float most = (origin.held() ? LIFE : STEADY_LIFE) * spell.power(), price = harsh ? 0.5F : 1;
		// Healing asks nobody's leave. Wounding goes by the same rules as any harm.
		List<LivingEntity> living = origin.level().getEntitiesOfClass(LivingEntity.class, reach.box(), entity -> entity != caster && entity.isAlive() && !entity.isSpectator()
			&& !(entity instanceof ArmorStand) && !entity.is(EntityTypeTags.UNDEAD) && reach.contains(entity.getBoundingBox().getCenter()) && (!harsh || Casting.canTouch(origin, entity)));
		for (LivingEntity entity : living) {
			float left = caster.hasInfiniteMaterials() ? Float.MAX_VALUE : caster.getHealth() - LEAST_HEALTH;
			float amount = Math.min(Math.min(most, left / price), harsh ? entity.getHealth() + entity.getAbsorptionAmount() : entity.getMaxHealth() - entity.getHealth());
			if (amount <= 0) {
				continue;
			}
			// Paid first, because a creature may hit back. Dying of that is an ordinary death.
			float before = caster.getHealth();
			if (!caster.hasInfiniteMaterials()) {
				// Straight from their health: armour and golden apples don't pay for it.
				caster.setHealth(before - amount * price);
			}
			if (harsh) {
				if (hurt.contains(entity)) {
					entity.damageCooldownTime = 0; // The pause after the hit of another heart would swallow this one.
				}
				if (!entity.hurtServer(origin.level(), Substance.MARROW.harm(origin.level().damageSources(), caster), amount)) {
					if (caster.isAlive()) {
						caster.setHealth(before);
					}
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
				origin.level().broadcastDamageEvent(caster, origin.level().damageSources().magic());
			}
			if (!caster.isAlive()) {
				return;
			}
		}
	}
}
