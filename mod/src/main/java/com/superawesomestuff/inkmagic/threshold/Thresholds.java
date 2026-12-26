package com.superawesomestuff.inkmagic.threshold;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import com.superawesomestuff.inkmagic.surface.InkworkEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The rings that wait to join with one that matches, also where nothing is loaded, and what goes through them. */
public final class Thresholds {
	/** How long someone has to crouch, and how long after leaving the ring they still count as standing in it, in ticks. */
	private static final int CROUCHES_FOR = 20, FORGOTTEN_AFTER = 15;
	private static final int MOST_FOLLOWERS = 16;
	/** How far below a ring on a wall or a ceiling to look for a floor, in blocks. */
	private static final int LOOKS_DOWN = 3;

	/**
	 * A ring that is closed and waits.
	 *
	 * @param address what has to be the same in both rings
	 */
	public record Ring(UUID drawing, UUID scribe, String address, Vec3 at, Vec3 out) {
		public static final Codec<Ring> CODEC = RecordCodecBuilder.create(ring -> ring.group(
			UUIDUtil.CODEC.fieldOf("drawing").forGetter(Ring::drawing),
			UUIDUtil.CODEC.fieldOf("scribe").forGetter(Ring::scribe),
			Codec.STRING.fieldOf("address").forGetter(Ring::address),
			Vec3.CODEC.fieldOf("at").forGetter(Ring::at),
			Vec3.CODEC.fieldOf("out").forGetter(Ring::out)).apply(ring, Ring::new));
	}

	/** @param burnt drawings that were used while they weren't loaded, and have to go when they are */
	private record Known(List<Ring> rings, Set<UUID> burnt) {
		private static final Known NONE = new Known(List.of(), Set.of());
		private static final Codec<Known> CODEC = RecordCodecBuilder.create(known -> known.group(
			Ring.CODEC.listOf().fieldOf("rings").forGetter(Known::rings),
			UUIDUtil.CODEC_SET.fieldOf("burnt").forGetter(Known::burnt)).apply(known, Known::new));
	}

	/**
	 * @param stood whether they have stood in the ring without crouching, so that nobody who crouched to draw it is taken along
	 * @param crouched when they were first seen crouching, or null if they stand
	 */
	private record Waiting(boolean stood, @Nullable Long crouched, long last) {
	}

	private static final AttachmentType<Known> KNOWN = AttachmentRegistry.create(Inkmagic.id("thresholds"), builder -> builder.persistent(Known.CODEC));
	private static final Map<ServerPlayer, Waiting> WAITING = new WeakHashMap<>();

	private Thresholds() {
	}

	/** Loads this class, which registers what it saves. */
	public static void register() {
	}

	/** A spell that does nothing until someone goes through. */
	public static boolean onlyWaits(Spell spell) {
		return spell.hearts().equals(List.of(Symbol.THRESHOLD));
	}

	/** The kinds of marks and which way they point. Sizes and numbers of them don't count, because nobody draws a ring twice the same. */
	public static Ring ring(UUID drawing, UUID scribe, Spell spell, Origin origin) {
		return new Ring(drawing, scribe, address(spell), origin.at(), origin.out());
	}

	private static String address(Spell spell) {
		return Stream.concat(spell.hearts().stream().map(Symbol::name),
			spell.marks().entrySet().stream().filter(mark -> mark.getValue() != 0).map(mark -> (mark.getValue() < 0 ? "-" : "+") + mark.getKey().name())).sorted().collect(Collectors.joining(" "));
	}

	/** Which rings of a drawing wait now. Tells the scribe of a new one whether it has found its match. */
	public static void open(ServerLevel level, UUID drawing, List<Ring> rings) {
		Known known = known(level);
		List<Ring> before = known.rings.stream().filter(ring -> ring.drawing.equals(drawing)).toList();
		if (before.equals(rings)) {
			return;
		}
		List<Ring> all = new ArrayList<>(known.rings);
		all.removeAll(before);
		all.addAll(rings);
		level.setAttached(KNOWN, new Known(List.copyOf(all), known.burnt));
		for (Ring ring : rings) {
			if (!before.contains(ring) && level.getServer().getPlayerList().getPlayer(ring.scribe) instanceof ServerPlayer scribe) {
				scribe.sendOverlayMessage(Component.translatable(nearest(level, ring.scribe, ring.address, ring.at, other -> !other.equals(ring)) == null ? "inkmagic.threshold.waits" : "inkmagic.threshold.joined"));
			}
		}
	}

	/** Whether this drawing was used up while it wasn't loaded. */
	public static boolean isBurnt(ServerLevel level, UUID drawing) {
		Known known = known(level);
		if (!known.burnt.contains(drawing)) {
			return false;
		}
		Set<UUID> burnt = new HashSet<>(known.burnt);
		burnt.remove(drawing);
		level.setAttached(KNOWN, new Known(known.rings, Set.copyOf(burnt)));
		return true;
	}

	/** Why a page or charm with this spell can't take its caster anywhere, or null if it can. */
	public static @Nullable Component refusal(ServerPlayer caster, Spell spell) {
		Ring there = nearest(caster.level(), caster.getUUID(), address(spell), caster.position(), ring -> true);
		return there == null ? Component.translatable("inkmagic.threshold.nowhere") : room(caster, caster.level(), there) == null ? Component.translatable("inkmagic.threshold.blocked") : null;
	}

	/**
	 * Takes the caster of a page or charm to the ring that matches it. A ring on a block takes whoever crouches in it, and what
	 * is in there with them.
	 *
	 * @param within whether something is in reach
	 * @param mayTake whether the caster may move it
	 */
	public static void cast(Spell spell, Origin origin, ServerPlayer caster, AABB box, Predicate<Entity> within, Predicate<Entity> mayTake) {
		ServerLevel level = origin.level();
		String address = address(spell);
		Ring here = known(level).rings.stream().filter(ring -> !origin.held() && ring.scribe.equals(caster.getUUID()) && ring.address.equals(address) && ring.at.equals(origin.at())).findFirst().orElse(null);
		Ring there = nearest(level, caster.getUUID(), address, origin.at(), ring -> !ring.equals(here));
		if (here == null) {
			if (there != null && take(caster, level, there)) {
				burn(level, there);
			}
			return;
		}
		List<ServerPlayer> crouching = level.getEntitiesOfClass(ServerPlayer.class, box, player -> player.isAlive() && !player.isSpectator() && within.test(player) && hasCrouched(player));
		if (there == null || crouching.isEmpty()) {
			return;
		}
		// Players go only if they ask for it. Creatures and items can't, so the rules for spells decide.
		List<Entity> going = new ArrayList<>(crouching);
		level.getEntities((Entity) null, box, entity -> (entity instanceof LivingEntity || entity instanceof ItemEntity) && !(entity instanceof Player)
			&& !entity.isPassenger() && !entity.isVehicle() && entity.canUsePortal(false) && within.test(entity) && mayTake.test(entity)).stream().limit(MOST_FOLLOWERS).forEach(going::add);
		boolean gone = false;
		for (ServerPlayer player : crouching) {
			gone |= take(player, level, there);
		}
		if (!gone) {
			crouching.forEach(player -> player.sendOverlayMessage(Component.translatable("inkmagic.threshold.blocked")));
			return;
		}
		going.stream().filter(entity -> !(entity instanceof Player)).forEach(entity -> take(entity, level, there));
		burn(level, here);
		burn(level, there);
	}

	private static boolean hasCrouched(ServerPlayer player) {
		long now = player.level().getGameTime();
		Waiting before = WAITING.get(player);
		boolean crouching = player.isShiftKeyDown(), here = before != null && now - before.last <= FORGOTTEN_AFTER;
		Waiting after = !crouching ? new Waiting(true, null, now) : new Waiting(here && before.stood, here && before.crouched != null ? before.crouched : now, now);
		WAITING.put(player, after);
		if (!crouching || !after.stood) {
			return false;
		}
		player.level().sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY(0.5), player.getZ(), 12, 0.3, 0.5, 0.3, 0.05);
		return now - after.crouched >= CROUCHES_FOR;
	}

	private static Known known(ServerLevel level) {
		return level.getAttachedOrElse(KNOWN, Known.NONE);
	}

	private static @Nullable Ring nearest(ServerLevel level, UUID scribe, String address, Vec3 from, Predicate<Ring> among) {
		return known(level).rings.stream().filter(ring -> ring.scribe.equals(scribe) && ring.address.equals(address) && among.test(ring))
			.min(Comparator.comparingDouble(ring -> ring.at.distanceToSqr(from))).orElse(null);
	}

	private static boolean take(Entity entity, ServerLevel level, Ring there) {
		Vec3 room = room(entity, level, there);
		if (room == null) {
			return false;
		}
		show(level, entity.position());
		entity.stopRiding();
		entity.teleportTo(room.x, room.y, room.z);
		entity.setDeltaMovement(Vec3.ZERO);
		entity.resetFallDistance();
		show(level, room);
		return true;
	}

	private static void show(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 30, 0.3, 0.6, 0.3, 0.1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
	}

	/** Where it can stand in front of a ring, or float if there's no floor near. Null if there's no space, or lava. */
	private static @Nullable Vec3 room(Entity entity, ServerLevel level, Ring ring) {
		double out = ring.out.y > 0.5 ? 0.05 : ring.out.y < -0.5 ? entity.getDimensions(Pose.STANDING).height() + 0.05 : entity.getBbWidth() / 2 + 0.05;
		Vec3 front = ring.at.add(ring.out.scale(out)), floating = null;
		level.getChunkAt(BlockPos.containing(front));
		Function<Vec3, AABB> box = at -> entity.getDimensions(Pose.STANDING).makeBoundingBox(at);
		for (int down = 0; down <= LOOKS_DOWN; down++) {
			Vec3 at = down == 0 ? front : new Vec3(front.x, Math.ceil(front.y) - down, front.z);
			if (!level.noCollision(entity, box.apply(at)) || level.getBlockStates(box.apply(at)).anyMatch(state -> state.getFluidState().is(FluidTags.LAVA))) {
				if (floating != null) {
					break;
				}
				continue;
			}
			if (floating == null) {
				floating = at;
			}
			if (!level.noCollision(entity, box.apply(at).move(0, -0.1, 0))) {
				return at;
			}
		}
		return floating;
	}

	/** Takes the whole drawing that a ring is part of. */
	private static void burn(ServerLevel level, Ring ring) {
		open(level, ring.drawing, List.of());
		level.sendParticles(ParticleTypes.FLAME, ring.at.x, ring.at.y, ring.at.z, 40, 0.5, 0.3, 0.5, 0.02);
		level.playSound(null, ring.at.x, ring.at.y, ring.at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 0.8F);
		if (level.getEntity(ring.drawing) instanceof InkworkEntity drawing) {
			drawing.discard();
			return;
		}
		Known known = known(level);
		Set<UUID> burnt = new HashSet<>(known.burnt);
		burnt.add(ring.drawing);
		level.setAttached(KNOWN, new Known(known.rings, Set.copyOf(burnt)));
	}
}
