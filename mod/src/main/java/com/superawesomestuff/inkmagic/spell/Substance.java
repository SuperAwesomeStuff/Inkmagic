package com.superawesomestuff.inkmagic.spell;

import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.Symbol;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;

/** What a heart is made of, and what that does to whatever it touches. A mix does what each of its substances does. */
enum Substance {
	EMBER(Symbol.EMBER, 0xFF8A2B, ParticleTypes.FLAME, SoundEvents.FIRECHARGE_USE, 0.1F, 1) {
		@Override
		void touch(Entity entity, float power, boolean soft) {
			entity.setTicksFrozen(0);
			if (!soft) {
				entity.igniteForSeconds(1 + power);
			}
		}

		@Override
		void touch(ServerLevel level, BlockPos pos, BlockState state, BlockChanges changes, boolean soft) {
			if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
				boolean evaporates = level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos);
				changes.turn(pos, (evaporates ? Blocks.AIR : Blocks.WATER).defaultBlockState());
			} else if (state.is(Blocks.SNOW)) {
				changes.turn(pos, Blocks.AIR.defaultBlockState());
			} else if (!soft && state.isAir() && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) {
				changes.fill(pos, BaseFireBlock.getState(level, pos));
			}
		}

		/** Dries and bakes. */
		@Override
		Block work(Block block) {
			return block == Blocks.PACKED_MUD || block == Blocks.CLAY ? Blocks.TERRACOTTA : block == Blocks.MUD ? Blocks.PACKED_MUD : block == Blocks.WET_SPONGE ? Blocks.SPONGE : block;
		}

		@Override
		DamageSource harm(DamageSources sources, Entity by) {
			return sources.source(DamageTypes.IN_FIRE, by);
		}
	},
	TIDE(Symbol.TIDE, 0x3FA9F5, ParticleTypes.SPLASH, SoundEvents.PLAYER_SPLASH, 0.6F, 0) {
		@Override
		void touch(Entity entity, float power, boolean soft) {
			entity.clearFire();
		}

		@Override
		Block work(Block block) {
			return block == Blocks.PACKED_MUD ? Blocks.MUD : block;
		}

		@Override
		void touch(ServerLevel level, BlockPos pos, BlockState state, BlockChanges changes, boolean soft) {
			if (state.getBlock() instanceof BaseFireBlock) {
				changes.turn(pos, Blocks.AIR.defaultBlockState());
			} else if (state.hasProperty(BlockStateProperties.MOISTURE)) {
				changes.turn(pos, state.setValue(BlockStateProperties.MOISTURE, FarmlandBlock.MAX_MOISTURE));
			} else if (state.is(Blocks.LAVA)) {
				changes.turn(pos, (state.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState());
			}
		}
	},
	LOAM(Symbol.LOAM, 0xB98A56, ParticleTypes.DUST_PLUME, SoundEvents.BRUSH_GRAVEL_COMPLETED, 0.4F, 1.5F) {
		@Override
		void touch(Entity entity, float power, boolean soft) {
			if (!soft && entity instanceof LivingEntity living) {
				living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
			}
		}
	},
	GALE(Symbol.GALE, 0xBFF5E0, ParticleTypes.CLOUD, SoundEvents.WIND_CHARGE_BURST.value(), 1.6F, 0) {
		@Override
		void touch(Entity entity, float power, boolean soft) {
			entity.resetFallDistance();
		}

		@Override
		void touch(ServerLevel level, BlockPos pos, BlockState state, BlockChanges changes, boolean soft) {
			if (state.is(Blocks.FIRE)) {
				changes.turn(pos, Blocks.AIR.defaultBlockState());
			}
		}
	},
	GLOW(Symbol.GLOW, 0xFFE99A, ParticleTypes.END_ROD, SoundEvents.AMETHYST_BLOCK_CHIME, 0, 0) {
		@Override
		void touch(Entity entity, float power, boolean soft) {
			if (entity instanceof LivingEntity living) {
				living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
			}
		}
	},
	RIME(Symbol.RIME, 0x9FE3FF, ParticleTypes.SNOWFLAKE, SoundEvents.PLAYER_HURT_FREEZE, 0.2F, 0.75F) {
		@Override
		void touch(Entity entity, float power, boolean soft) {
			entity.clearFire();
			if (!soft && entity.canFreeze()) {
				entity.setTicksFrozen(Math.min(entity.getTicksRequiredToFreeze() + 100, entity.getTicksFrozen() + Math.round(60 * power)));
			}
		}

		@Override
		void touch(ServerLevel level, BlockPos pos, BlockState state, BlockChanges changes, boolean soft) {
			if (state.is(Blocks.WATER) && state.getFluidState().is(Fluids.WATER)) {
				changes.turn(pos, Blocks.ICE.defaultBlockState());
			} else if (state.getBlock() instanceof BaseFireBlock) {
				changes.turn(pos, Blocks.AIR.defaultBlockState());
			}
		}

		@Override
		DamageSource harm(DamageSources sources, Entity by) {
			return sources.source(DamageTypes.FREEZE, by);
		}
	},
	VERDURE(Symbol.VERDURE, 0x7ED957, ParticleTypes.HAPPY_VILLAGER, SoundEvents.BONE_MEAL_USE, 0, 0) {
		@Override
		void touch(ServerLevel level, BlockPos pos, BlockState state, BlockChanges changes, boolean soft) {
			if (state.getBlock() instanceof BonemealableBlock && level.getRandom().nextInt(4) == 0) {
				changes.change(pos, state, () -> BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, pos));
			}
		}
	},
	VOLT(Symbol.VOLT, 0xC79BFF, ParticleTypes.ELECTRIC_SPARK, SoundEvents.TRIDENT_THUNDER.value(), 0.3F, 2) {
		/** Melts, as lightning does on a beach. */
		@Override
		Block work(Block block) {
			return block == Blocks.SAND || block == Blocks.RED_SAND ? Blocks.GLASS : block;
		}

		@Override
		DamageSource harm(DamageSources sources, Entity by) {
			return sources.source(DamageTypes.LIGHTNING_BOLT, by);
		}
	},
	/** What the forbidden ones do is in {@link Forbidden}. */
	MARROW(Symbol.MARROW, 0xD1495B, ParticleTypes.CRIMSON_SPORE, SoundEvents.WARDEN_HEARTBEAT, 0, 0),
	YORE(Symbol.YORE, 0xE3B873, ParticleTypes.WAX_ON, SoundEvents.BELL_RESONATE, 0, 0),
	THRESHOLD(Symbol.THRESHOLD, 0x8F7BFF, ParticleTypes.REVERSE_PORTAL, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 0, 0);

	/** In the no_knockback tag, because a spell does its own pushing. */
	private static final ResourceKey<DamageType> SPELL = ResourceKey.create(Registries.DAMAGE_TYPE, Inkmagic.id("spell"));

	final Symbol heart;
	final int colour;
	final ParticleOptions particle;
	final SoundEvent sound;
	/** How hard it shoves, and how much it hurts, at a power of 1. */
	final float force, harm;

	Substance(Symbol heart, int colour, ParticleOptions particle, SoundEvent sound, float force, float harm) {
		this.heart = heart;
		this.colour = colour;
		this.particle = particle;
		this.sound = sound;
		this.force = force;
		this.harm = harm;
	}

	static Substance of(Symbol heart) {
		for (Substance substance : values()) {
			if (substance.heart == heart) {
				return substance;
			}
		}
		throw new IllegalArgumentException(heart + " isn't a heart");
	}

	void touch(Entity entity, float power, boolean soft) {
	}

	void touch(ServerLevel level, BlockPos pos, BlockState state, BlockChanges changes, boolean soft) {
	}

	/** What it makes of a block, wherever that came from: the world, or a lattice of another heart in the same spell. */
	Block work(Block block) {
		return block;
	}

	/** Always names who cast it, because PvP and team rules go by that. */
	DamageSource harm(DamageSources sources, Entity by) {
		return sources.source(SPELL, by);
	}
}
