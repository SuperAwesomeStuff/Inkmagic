package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.copybook.Trials;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import com.superawesomestuff.inkmagic.threshold.Thresholds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Makes a spell happen once. Marks decide where it reaches and how it moves things, and hearts what it does to them. */
public final class Casting {
	/** How many blocks one casting may look at and change. */
	static final int MOST_LOOKED_AT = 4000;
	private static final int MOST_CHANGED = 48;
	/** Where water runs. */
	private static final List<Direction> LEAKS = List.of(Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
	/** A beam shows from this far out, or its start would cover the caster's whole screen. */
	private static final double CLEAR_VIEW = 2;
	private static final double MOST_WAVER = Math.toRadians(35);

	private Casting() {
	}

	public static void cast(Spell spell, Origin origin) {
		cast(spell, origin, true);
		if (origin.caster() != null && Forbidden.limits(origin.level(), spell.hearts())) {
			origin.caster().sendOverlayMessage(Forbidden.refusal());
		}
	}

	/** @param loud a spell that works for minutes would drown out and hide everything if each casting made a sound and a cloud */
	public static void cast(Spell drawn, Origin origin, boolean loud) {
		ServerLevel level = origin.level();
		if (drawn.hearts().isEmpty()) {
			pop(origin);
			return;
		}
		Spell spell = Forbidden.allowed(drawn, level);
		if (spell.hearts().isEmpty()) {
			return;
		}
		// Weakest first: the pause after a hit remembers the last one, so ending on the hardest keeps quick casts from adding up.
		List<Substance> substances = spell.hearts().stream().map(Substance::of).sorted(Comparator.comparingDouble(substance -> substance.harm)).toList();
		Vec3 aim = waver(origin.aim(spell), spell.steadiness(), level.getRandom());
		if (Thresholds.onlyWaits(spell.hearts())) {
			// Its marks are only there to match another ring's.
			show(substances, origin, Reach.of(new Spell(spell.hearts(), Map.of(), spell.power(), 1, spell.seconds(), 0, 0), origin.at(), origin.out()), spell.power(), loud);
			return;
		}
		Reach reach = Reach.of(spell, origin.at(), aim);
		// Without a caster there's nobody to answer for harm.
		boolean soft = spell.amount(Symbol.HUSH) > 0 || origin.caster() == null;
		Set<Entity> hurt = new HashSet<>();
		for (Entity entity : level.getEntities((Entity) null, reach.box(), entity -> canTouch(origin, entity))) {
			Vec3 middle = entity.getBoundingBox().getCenter();
			if (reach.contains(middle) && !(origin.held() && entity == origin.caster() && spell.amount(Symbol.BLOOM) == 0 && spell.amount(Symbol.LOFT) == 0)) {
				if (touch(spell, substances, origin, reach, aim, entity, middle, soft)) {
					hurt.add(entity);
				}
			}
		}
		Forbidden.work(spell, origin, reach, hurt);
		changeBlocks(spell, substances, origin, reach, soft);
		show(substances, origin, reach, spell.power(), loud);
	}

	/** A ring with nothing in it lets go of its magic at once: a harmless push. */
	private static void pop(Origin origin) {
		for (Entity entity : origin.level().getEntities(origin.caster(), AABB.ofSize(origin.at(), 4, 4, 4), entity -> canTouch(origin, entity))) {
			push(entity, entity.position().subtract(origin.at()).normalize().scale(0.4));
		}
		Vec3 at = origin.at();
		origin.level().sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.05);
		origin.level().playSound(null, at.x, at.y, at.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.PLAYERS, 1, 1);
	}

	/**
	 * Not decorations, which fall off at the slightest push, and not players that the caster couldn't hit by hand.
	 */
	public static boolean canTouch(Origin origin, Entity entity) {
		if (!entity.isAlive() || entity.isSpectator() || entity instanceof BlockAttachedEntity || entity instanceof ArmorStand) {
			return false;
		}
		if (!(entity instanceof Player player) || player == origin.caster()) {
			return true;
		}
		return origin.caster() == null ? origin.level().isPvpAllowed() : origin.caster().canHarmPlayer(player);
	}

	/** An unsteady spell goes off to one side, by up to 35 degrees. */
	private static Vec3 waver(Vec3 aim, float steadiness, RandomSource random) {
		Vec3 aside = aim.cross(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()));
		if (aside.lengthSqr() < 1e-6) {
			return aim;
		}
		double off = MOST_WAVER * (1 - steadiness) * (1 - steadiness) * random.nextDouble();
		return aim.scale(Math.cos(off)).add(aside.normalize().scale(Math.sin(off)));
	}

	/** Returns whether it hurt. */
	private static boolean touch(Spell spell, List<Substance> substances, Origin origin, Reach reach, Vec3 aim, Entity entity, Vec3 middle, boolean soft) {
		float hush = spell.amount(Symbol.HUSH), force = 0;
		if (entity instanceof LivingEntity living && origin.caster() != null) {
			Trials.touched(origin.caster(), living);
		}
		boolean hurt = false, sync = entity.syncVelocity;
		for (Substance substance : substances) {
			substance.touch(entity, spell.power(), soft);
			force += substance.force;
			if (!soft && substance.harm > 0 && entity instanceof LivingEntity living && origin.caster() != null) {
				// The pause after a hit would swallow the harm of the next heart. A hit from before this casting keeps its pause.
				if (hurt) {
					living.damageCooldownTime = 0;
				}
				boolean alive = living.isAlive();
				hurt |= living.hurtServer(origin.level(), substance.harm(origin.level().damageSources(), origin.caster()), substance.harm * spell.power() * (1 - 0.25F * hush));
				if (alive && !living.isAlive()) {
					Trials.struck(origin.caster(), living);
				}
			}
		}
		// Harm makes the server send a player the speed it believes they have, which would undo the push below.
		entity.syncVelocity = sync;
		Vec3 fromLine = middle.subtract(reach.nearestOnLine(middle));
		Vec3 outward = fromLine.lengthSqr() < 1e-4 ? Vec3.ZERO : fromLine.normalize();
		// Every heart can move things a little when a mark asks it to. Only some do it by themselves.
		float asked = Math.max(force, 0.4F);
		Vec3 along = aim.scale(spell.amount(Symbol.LANCE) == 0 ? force : asked * Math.signum(spell.amount(Symbol.LANCE)));
		Vec3 motion = along
			.add(outward.scale(asked * Math.clamp(spell.amount(Symbol.BLOOM) - spell.amount(Symbol.KNOT), -2, 2)))
			.add(0, asked * spell.amount(Symbol.LOFT), 0);
		push(entity, motion.scale(0.5 * spell.power() * (hush > 0 ? 0.5 : 1)));
		return hurt;
	}

	private static void push(Entity entity, Vec3 motion) {
		if (motion.lengthSqr() < 1e-4 || !entity.isPushable() && entity instanceof LivingEntity) {
			return;
		}
		Push push = new Push(motion);
		if (entity instanceof ServerPlayer player) {
			ServerPlayNetworking.send(player, push);
			if (motion.y > 0) {
				player.connection.resetFlyingTicks(); // Or the server would kick them for flying.
				Trials.lifted(player);
			}
		} else {
			entity.setDeltaMovement(push.on(entity.getDeltaMovement()));
			entity.syncVelocity = true;
		}
	}

	private static void changeBlocks(Spell spell, List<Substance> substances, Origin origin, Reach reach, boolean soft) {
		ServerLevel level = origin.level();
		BlockChanges changes = new BlockChanges(level, origin.caster(), MOST_CHANGED);
		float lattice = spell.amount(Symbol.LATTICE), knot = spell.amount(Symbol.KNOT);
		Block solid = solid(spell);
		boolean water = solid == Blocks.AIR && lattice != 0 && substances.contains(Substance.TIDE);
		List<BlockPos> toFill = new ArrayList<>();
		List<AABB> ink = water ? Surfaces.inkNear(level, reach.box()) : List.of();
		int looked = 0;
		for (BlockPos pos : inside(reach)) {
			if (looked++ >= MOST_LOOKED_AT) {
				break;
			}
			BlockState state = level.getBlockState(pos);
			if (lattice > 0 && water) {
				if (ink.stream().noneMatch(new AABB(pos)::intersects)) {
					toFill.add(pos);
				}
				continue;
			}
			if (lattice < 0 && !soft && water && state.is(Blocks.WATER)) {
				changes.turn(pos, Blocks.AIR.defaultBlockState());
				continue;
			}
			// A lattice or ice that covered its own drawing, or a spell that dug it up, would stop at once.
			double out = Vec3.atCenterOf(pos).subtract(origin.at()).dot(origin.out());
			if (!origin.held() && (out > 0 && out < 1 ? lattice > 0 || !state.getFluidState().isEmpty() : (lattice < 0 || knot < 0) && out < 0 && out > -1)) {
				continue;
			}
			if (lattice > 0) {
				if (solid != Blocks.AIR && level.isUnobstructed(null, solid.defaultBlockState().getCollisionShape(level, pos).move(pos))) {
					changes.fill(pos, solid.defaultBlockState());
				}
				continue;
			}
			if (lattice < 0 && !soft && solid != Blocks.AIR && state.is(solid)) {
				changes.breakUp(pos, Float.MAX_VALUE);
				continue;
			}
			if (knot < 0 && !soft && substances.contains(Substance.LOAM)) {
				changes.breakUp(pos, 1.5F * spell.power());
				continue;
			}
			for (Substance substance : substances) {
				Block worked = substance.work(state.getBlock());
				if (worked == state.getBlock()) {
					substance.touch(level, pos, state, changes, soft);
				} else {
					changes.turn(pos, worked.defaultBlockState());
				}
			}
		}
		pour(level, toFill, changes);
	}

	/** Fills whatever holds water, from the bottom up. Where it would run out over the land there's none, or a spell could flood a town. */
	private static void pour(ServerLevel level, List<BlockPos> places, BlockChanges changes) {
		Set<BlockPos> water = places.stream().filter(pos -> {
			BlockState state = level.getBlockState(pos);
			return state.canBeReplaced() && !state.getFluidState().is(FluidTags.LAVA) && !level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos);
		}).collect(Collectors.toCollection(HashSet::new));
		while (water.removeIf(pos -> LEAKS.stream().anyMatch(side -> !water.contains(pos.relative(side)) && !holdsWater(level, pos.relative(side), side.getOpposite())))) {
			// Without that place, the ones beside it may leak too.
		}
		water.stream().sorted(Comparator.comparingInt(BlockPos::getY)).forEach(pos -> {
			if (!level.getFluidState(pos).isSource()) {
				changes.fill(pos, Blocks.WATER.defaultBlockState());
			}
		});
	}

	private static boolean holdsWater(ServerLevel level, BlockPos pos, Direction side) {
		BlockState state = level.getBlockState(pos);
		// A full block of snow is sturdy, but water washes it away.
		return !state.canBeReplaced() && state.isFaceSturdy(level, pos, side) || state.getFluidState().isSource() && state.getFluidState().is(FluidTags.WATER);
	}

	/** Nearest first, so that a spell that runs out of changes leaves the far end undone. */
	static List<BlockPos> inside(Reach reach) {
		List<BlockPos> inside = new ArrayList<>();
		AABB box = reach.box();
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.getMinPosition()), BlockPos.containing(box.getMaxPosition()))) {
			if (reach.contains(Vec3.atCenterOf(pos))) {
				inside.add(pos.immutable());
			}
		}
		inside.sort(Comparator.comparingDouble(pos -> pos.distToCenterSqr(reach.from())));
		return inside;
	}

	/** What a lattice is built from: the solid of the first heart that has one, worked on by all the others. */
	private static Block solid(Spell spell) {
		List<Substance> substances = spell.hearts().stream().map(Substance::of).toList();
		Substance builder = substances.stream().filter(substance -> solid(substance) != Blocks.AIR).findFirst().orElse(null);
		Block block = builder == null ? Blocks.AIR : solid(builder);
		for (Substance substance : substances) {
			block = substance == builder ? block : substance.work(block);
		}
		return block;
	}

	/** What a lattice of this substance is built from. Air means that it can't hold a shape. */
	private static Block solid(Substance substance) {
		return switch (substance) {
			case LOAM -> Blocks.PACKED_MUD;
			case RIME -> Blocks.PACKED_ICE;
			case VERDURE -> Blocks.MOSS_BLOCK;
			case GLOW -> Blocks.LIGHT;
			// Tide builds with water, which can't stand by itself: see pour.
			case EMBER, TIDE, GALE, VOLT, MARROW, YORE, THRESHOLD -> Blocks.AIR;
		};
	}

	private static void show(List<Substance> substances, Origin origin, Reach reach, float power, boolean loud) {
		ServerLevel level = origin.level();
		Vec3 line = reach.to().subtract(reach.from());
		int steps = 1 + (int) line.length();
		for (Substance substance : substances) {
			for (int i = 0; i <= steps; i++) {
				Vec3 at = reach.from().add(line.scale((double) i / steps));
				double spread = reach.width() / 2;
				if (i < steps && at.distanceTo(origin.at()) < CLEAR_VIEW) {
					continue;
				}
				level.sendParticles(substance.particle, at.x, at.y, at.z, Math.round((6 + 4 * power) / (loud ? 1 : 3)), spread, spread, spread, 0.02);
			}
			if (loud) {
				level.playSound(null, reach.from().x, reach.from().y, reach.from().z, substance.sound, SoundSource.PLAYERS, 0.7F, 1.2F - 0.08F * power);
			}
		}
	}
}
