package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.Rules;
import com.superawesomestuff.inkmagic.copybook.Trials;
import com.superawesomestuff.inkmagic.echo.EchoBlock;
import com.superawesomestuff.inkmagic.echo.EchoEntity;
import com.superawesomestuff.inkmagic.echo.Past;
import com.superawesomestuff.inkmagic.mixin.ExhaustionAccessor;
import com.superawesomestuff.inkmagic.mixin.LastHurtAccessor;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import com.superawesomestuff.inkmagic.threshold.Thresholds;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Hearts that work on what magic shouldn't touch. They're found in dangerous places, always cost the caster, and a game rule turns them off. */
public final class Forbidden {
	public static final Set<Symbol> HEARTS = Arrays.stream(Symbol.values()).filter(symbol -> symbol.forbidden).collect(Collectors.toUnmodifiableSet());
	/** Health for each creature at a power of 1: once from a page, and each half second from a drawing that keeps working. */
	private static final float LIFE = 5, STEADY_LIFE = 1;
	private static final float LEAST_HEALTH = 1;
	/** Of the time that ink with the same neatness works. */
	private static final float ECHO_LASTS = 0.5F;
	/** In exhaustion, for each block. A point of food or saturation is worth 4, and the game forgets what is above 40. */
	private static final float ECHO_COSTS = 0.75F, EXHAUSTION_FOR_A_POINT = 4, MOST_EXHAUSTION = 40;
	private static final int MOST_ECHOES = 48;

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
		if (caster == null || !caster.isAlive() || caster.isSpectator()) {
			return;
		}
		if (spell.hearts().contains(Symbol.MARROW)) {
			moveLife(spell, origin, caster, reach, hurt);
		}
		if (spell.hearts().contains(Symbol.YORE)) {
			bringBack(spell, origin, caster, reach);
		}
		if (spell.hearts().contains(Symbol.THRESHOLD)) {
			Thresholds.cast(spell, origin, caster, reach.box(), entity -> reach.contains(entity.getBoundingBox().getCenter()), entity -> Casting.canTouch(origin, entity));
		}
	}

	/** Puts echoes where blocks were lost, until the caster has nothing left to go hungry with. */
	private static void bringBack(Spell spell, Origin origin, ServerPlayer caster, Reach reach) {
		ServerLevel level = origin.level();
		BlockChanges changes = new BlockChanges(level, caster, MOST_ECHOES);
		FoodData food = caster.getFoodData();
		// Other castings in this tick haven't made them hungry yet.
		float left = caster.hasInfiniteMaterials() ? Float.MAX_VALUE
			: Math.min(MOST_EXHAUSTION, (food.getFoodLevel() + food.getSaturationLevel()) * EXHAUSTION_FOR_A_POINT) - ((ExhaustionAccessor) food).inkmagic$getExhaustion();
		int ticks = Math.round(20 * spell.seconds() * ECHO_LASTS);
		List<AABB> inked = Surfaces.inkNear(level, reach.box());
		for (BlockPos pos : Casting.inside(reach).stream().limit(Casting.MOST_LOOKED_AT).toList()) {
			if (left < ECHO_COSTS) {
				return;
			}
			BlockState now = level.getBlockState(pos), past = level.getBlockEntity(pos) instanceof EchoEntity echo ? echo.past() : Past.at(level, pos);
			// A new echo would wipe a drawing for good, or stop this one. One that is already there may have been drawn on.
			AABB space = new AABB(pos).deflate(0.01);
			if (past == null || !hasRoom(now) || !now.is(EchoBlock.ECHO) && inked.stream().anyMatch(space::intersects) || !level.isUnobstructed(null, past.getCollisionShape(level, pos).move(pos))) {
				continue;
			}
			// An echo that is about to wear off counts as the gap that it fills.
			if (changes.change(pos, now.is(EchoBlock.ECHO) ? Blocks.AIR.defaultBlockState() : now, () -> EchoBlock.place(level, pos, past, ticks))) {
				caster.causeFoodExhaustion(ECHO_COSTS);
				left -= ECHO_COSTS;
			}
		}
	}

	/** Only where nothing would be lost. When an echo wears off, it leaves air, and water can flow back but a spring can't. */
	private static boolean hasRoom(BlockState now) {
		return now.isAir() || now.getBlock() instanceof BaseFireBlock || now.getBlock() instanceof LiquidBlock && !now.getFluidState().isSource()
			|| now.is(EchoBlock.ECHO) && now.getValue(EchoBlock.FADING);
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
		int totems = totems(entity);
		float before = entity.getHealth() + entity.getAbsorptionAmount(), hardest = again ? pause.inkmagic$getLastHurt() : 0;
		if (again) {
			entity.damageCooldownTime = 0;
		}
		entity.hurtServer(origin.level(), Substance.MARROW.harm(origin.level().damageSources(), caster), amount);
		// The pause has to remember the hardest hit of the casting, or drawings that overlap would add up.
		pause.inkmagic$setLastHurt(Math.max(hardest, pause.inkmagic$getLastHurt()));
		// A totem gives new health after all of the old is gone.
		return totems(entity) < totems ? before : before - entity.getHealth() - entity.getAbsorptionAmount();
	}

	private static int totems(LivingEntity entity) {
		return (int) Arrays.stream(InteractionHand.values()).filter(hand -> entity.getItemInHand(hand).has(DataComponents.DEATH_PROTECTION)).count();
	}
}
