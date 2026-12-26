package com.superawesomestuff.inkmagic.charm;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Pages fixed to items. A page is kept with its ring open, and the item closes it for a moment whenever it does its job. */
public final class Charms {
	/** Other mods' tools can break many blocks at once, and nobody jumps faster. */
	private static final int TICKS_BETWEEN = 5;
	/** On a block a spell acts for as long as its ink lasts. On an item, each time counts as this much of that. */
	private static final float SECONDS_A_TIME = 5;
	private static final Map<ServerPlayer, Map<Job, Long>> LAST = new WeakHashMap<>();

	private Charms() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Inkmagic.id("charm"), CharmRecipe.SERIALIZER);
		PayloadTypeRegistry.serverboundPlay().register(AirJump.TYPE, AirJump.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AirJump.TYPE, (packet, context) -> jump(context.player()));
		PlayerBlockBreakEvents.AFTER.register((level, breaker, pos, state, contents) -> {
			if (breaker instanceof ServerPlayer player) {
				setOff(player, player.getMainHandItem(), Job.BREAK, struck(player, Vec3.atCenterOf(pos)));
			}
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((hurt, source, dealt, taken, blocked) -> {
			if (!blocked) {
				hit(hurt, source);
			}
			if (blocked && hurt instanceof ServerPlayer player) {
				setOff(player, player.getUseItem(), Job.BLOCK, facing(player, player.position().add(0, player.getBbHeight() * 0.6, 0).add(player.getLookAngle().scale(0.5)), player.getLookAngle(), true));
			}
		});
		// A blow that kills isn't in the event above.
		ServerLivingEntityEvents.AFTER_DEATH.register(Charms::hit);
	}

	private static void hit(LivingEntity hurt, DamageSource source) {
		// Only a blow by hand. The spell of a charm hurts too, and would set itself off again.
		if (source.is(DamageTypeTags.IS_PLAYER_ATTACK) && source.getEntity() instanceof ServerPlayer player) {
			setOff(player, player.getMainHandItem(), Job.HIT, struck(player, hurt.getBoundingBox().getCenter()));
		}
	}

	/** Whether the player's boots would do something if they jumped now. Runs on both sides. */
	public static boolean canJump(Player player) {
		return boots(player).has(InkItems.CHARM) && Job.JUMP.suits(boots(player)) && !player.onGround() && !player.isInWater() && !player.isInLava() && !player.onClimbable()
			&& !player.isPassenger() && !player.getAbilities().flying && !player.isFallFlying() && !player.isSpectator();
	}

	public static void jump(ServerPlayer player) {
		if (canJump(player)) {
			// The drawing is on the sole and pushes up. Its top points ahead, so marks there lean the jump forwards.
			setOff(player, boots(player), Job.JUMP, facing(player, player.position(), new Vec3(0, 1, 0), false));
		}
	}

	private static ItemStack boots(Player player) {
		return player.getItemBySlot(EquipmentSlot.FEET);
	}

	/** Just in front of whatever the item struck, because a spell reaches out from its drawing and not back. */
	private static Origin struck(ServerPlayer player, Vec3 middle) {
		return facing(player, middle.subtract(player.getLookAngle().scale(0.75)), player.getLookAngle(), true);
	}

	/** A drawing that faces {@code out}, turned so that its right is the player's right. */
	private static Origin facing(ServerPlayer player, Vec3 at, Vec3 out, boolean held) {
		Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
		return new Origin(player.level(), player, at, out, right, out.y > 0.99 ? Vec3.directionFromRotation(0, player.getYRot()).scale(-1) : out.cross(right).normalize(), held);
	}

	private static void setOff(ServerPlayer player, ItemStack item, Job job, Origin origin) {
		Charm charm = item.get(InkItems.CHARM);
		long now = player.level().getGameTime();
		Map<Job, Long> last = LAST.computeIfAbsent(player, any -> new EnumMap<>(Job.class));
		if (charm == null || !job.suits(item) || now - last.getOrDefault(job, Long.MIN_VALUE / 2) < TICKS_BETWEEN) {
			return;
		}
		last.put(job, now);
		Pages.read(player, charm.drawing(), inkworks -> {
			// Reading takes a moment, and the item may be gone or have another charm by then.
			Charm still = item.get(InkItems.CHARM);
			if (still == null || !still.drawing().equals(charm.drawing()) || !player.isAlive() || player.level() != origin.level() || !Pages.explain(player, inkworks)) {
				return;
			}
			float wear = 0;
			for (Inkwork inkwork : inkworks) {
				if (!inkwork.unreadable()) {
					Spell spell = Spell.of(inkwork, inkwork.radius() * PageDrawing.BLOCKS);
					Casting.cast(spell, origin);
					wear = Math.max(wear, SECONDS_A_TIME / spell.seconds());
				}
			}
			if (player.hasInfiniteMaterials()) {
				return;
			}
			if (still.worn() + wear >= 1) {
				item.remove(InkItems.CHARM);
			} else {
				item.set(InkItems.CHARM, new Charm(still.drawing(), still.worn() + wear));
			}
		});
	}
}
