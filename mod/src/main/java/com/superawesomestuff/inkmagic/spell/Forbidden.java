package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.Rules;
import com.superawesomestuff.inkmagic.copybook.Trials;
import com.superawesomestuff.inkmagic.mixin.LastHurtAccessor;
import com.superawesomestuff.inkmagic.reading.Symbol;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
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
	public static final Set<Symbol> HEARTS = Arrays.stream(Symbol.values()).filter(symbol -> symbol.forbidden).collect(Collectors.toUnmodifiableSet());
	/** Health for each creature at a power of 1: once from a page, and each half second from a drawing that keeps working. */
	private static final float LIFE = 5, STEADY_LIFE = 1;
	private static final float LEAST_HEALTH = 1;

	private Forbidden() {
	}

	/** Whether these hearts can do nothing at all here, because a game rule turns every one of them off. */
	public static boolean refuses(ServerLevel level, Collection<Symbol> hearts) {
		return HEARTS.containsAll(hearts) && limits(level, hearts);
	}

	/** Whether a game rule turns some of these symbols off here. */
	public static boolean limits(ServerLevel level, Collection<Symbol> symbols) {
		return !Collections.disjoint(symbols, HEARTS) && !level.getGameRules().get(Rules.FORBIDDEN_MAGIC);
	}

	public static Component refusal() {
		return Component.translatable("inkmagic.forbidden.refused");
	}

	/** The spell without what isn't allowed here. */
	static Spell allowed(Spell spell, ServerLevel level) {
		if (!limits(level, spell.hearts())) {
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
			float amount = Math.min(most, left / price);
			if (!harsh) {
				amount = Math.min(amount, entity.getMaxHealth() - entity.getHealth());
			}
			if (amount <= 0) {
				continue;
			}
			if (!caster.hasInfiniteMaterials()) {
				// Straight from their health: armour and golden apples don't pay for it. And paid first, because a creature may
				// hit back. Dying of that is an ordinary death.
				caster.setHealth(caster.getHealth() - amount * price);
			}
			if (harsh) {
				float lost = Math.clamp(wound(origin, caster, entity, amount, hurt.contains(entity)), 0, amount);
				if (caster.isAlive() && !caster.hasInfiniteMaterials()) {
					// Armour, a shield or a recent hit may have stopped some of it, or there was less left to take.
					caster.setHealth(caster.getHealth() + (amount - lost) * price);
				}
				if (lost == 0) {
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

	/**
	 * @param again another heart of the same casting has just hurt it. The pause after that hit would swallow this one.
	 * @return the health it lost
	 */
	private static float wound(Origin origin, ServerPlayer caster, LivingEntity entity, float amount, boolean again) {
		LastHurtAccessor pause = (LastHurtAccessor) entity;
		float before = entity.getHealth() + entity.getAbsorptionAmount(), hardest = again ? pause.inkmagic$getLastHurt() : 0;
		if (again) {
			entity.damageCooldownTime = 0;
		}
		entity.hurtServer(origin.level(), Substance.MARROW.harm(origin.level().damageSources(), caster), amount);
		// The pause has to remember the hardest hit of the casting, or drawings that overlap would add up.
		pause.inkmagic$setLastHurt(Math.max(hardest, pause.inkmagic$getLastHurt()));
		return before - entity.getHealth() - entity.getAbsorptionAmount();
	}
}
