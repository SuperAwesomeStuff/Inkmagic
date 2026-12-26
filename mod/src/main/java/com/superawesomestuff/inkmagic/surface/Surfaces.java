package com.superawesomestuff.inkmagic.surface;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.spell.BlockChanges;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/** Drawing on blocks. */
public final class Surfaces {
	private static final ResourceKey<EntityType<?>> INKWORK_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Inkmagic.id("inkwork"));
	public static final EntityType<InkworkEntity> INKWORK = Registry.register(BuiltInRegistries.ENTITY_TYPE, INKWORK_KEY,
		EntityType.Builder.<InkworkEntity>of(InkworkEntity::new, MobCategory.MISC).sized(0.1F, 0.1F).fireImmune().noLootTable().clientTrackingRange(6).build(INKWORK_KEY));
	/** Pen moves that rub out ink take away everything this close, in blocks. */
	private static final float RUBBER = 0.1F;
	/** Lines this close to a drawing on the same surface, in blocks, belong to it. */
	private static final float NEAR = 0.75F;
	private static final int MOST_NEARBY = 24;
	/** How far away to look for them, in blocks. Further than one reaches, because the game files them under the block they started on. */
	private static final double AROUND = 8, REACHING = 16;
	/** Blocks take rougher lines than paper: this much line costs as much ink as one page width. */
	private static final float BLOCKS_FOR_A_PAGE = 2;
	/** A fast hand leaves dots far apart. They are filled in to this distance, so that rubbing and broken blocks can take part of a line. */
	private static final float FILLED = 0.1F;
	/** A piece of line can't honestly be longer than this, in blocks. */
	private static final float LONGEST = 40;
	/** A hand moves a pen over a few hundred dots a second. */
	private static final int MOST_DOTS_A_SECOND = 3000;
	/** The shortest line still has to be compared with all the ink around it. */
	private static final int LEAST_COUNTED = 20;
	private static final Map<ServerPlayer, Handled> HANDLED = new WeakHashMap<>();

	/** How many dots of a player's lines were handled in a second. */
	private record Handled(long second, int dots) {
	}

	private Surfaces() {
	}

	public static void register() {
		Readings.register();
		PayloadTypeRegistry.serverboundPlay().register(PenStroke.TYPE, PenStroke.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ShowInkwork.TYPE, ShowInkwork.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PenStroke.TYPE, (packet, context) -> {
			if (!hasTime(context.player(), packet.stroke())) {
				return;
			}
			if (packet.kind() == PenStroke.Kind.RUB) {
				rub(context.player(), packet.surface(), packet.stroke());
			} else {
				draw(context.player(), packet.surface(), packet.stroke(), packet.kind() == PenStroke.Kind.CONTINUE);
			}
		});
		EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
			if (entity instanceof InkworkEntity inkwork) {
				ServerPlayNetworking.send(player, inkwork.packet());
			}
		});
		// With a pen, the attack button rubs out ink instead of breaking blocks.
		AttackBlockCallback.EVENT.register((player, level, hand, pos, face) -> holdsPen(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> player.getItemInHand(hand).is(Items.HONEYCOMB) ? wax(player, level, player.getItemInHand(hand), hit) : InteractionResult.PASS);
	}

	/** Every dot costs the server time, whether it's accepted or not, and so do the ones that are filled in. */
	private static boolean hasTime(ServerPlayer player, Stroke stroke) {
		long second = player.level().getGameTime() / 20;
		Handled before = HANDLED.get(player);
		int dots = Math.max(stroke.dots().size(), LEAST_COUNTED) + (int) Math.min(stroke.length() / FILLED, MOST_DOTS_A_SECOND) + (before != null && before.second == second ? before.dots : 0);
		HANDLED.put(player, new Handled(second, dots));
		return dots <= MOST_DOTS_A_SECOND;
	}

	/** In the main hand, so that the other hand's item doesn't act on the block as well. */
	public static boolean holdsPen(Player player) {
		return !player.isSpectator() && player.mayBuild() && player.getMainHandItem().is(InkItems.PEN);
	}

	/** Whether the block has a whole side there with nothing against it. */
	public static boolean holdsInk(Level level, BlockPos pos, Direction face) {
		BlockPos front = pos.relative(face);
		return level.getBlockState(pos).isFaceSturdy(level, pos, face) && !level.getBlockState(front).isFaceSturdy(level, front, face.getOpposite());
	}

	/** In page widths, like the ink in a pen. */
	public static float inkFor(Stroke stroke) {
		return new PageDrawing(InkworkReader.VERSION, List.of(stroke)).inkUsed() * PageDrawing.SIZE / BLOCKS_FOR_A_PAGE;
	}

	/**
	 * The client says where the line went. Everything about it is checked here.
	 *
	 * @param continues whether it's more of the line that ended where this one starts
	 */
	public static void draw(ServerPlayer player, Surface surface, Stroke drawn, boolean continues) {
		if (!holdsPen(player) || drawn.length() == 0) {
			return;
		}
		ServerLevel level = player.level();
		if (!canReach(player, surface, drawn)) {
			player.sendOverlayMessage(Component.translatable("inkmagic.surface.refused"));
			return;
		}
		Stroke stroke = filled(drawn);
		if (!under(surface, stroke).stream().allMatch(under -> level.isLoaded(under) && holdsInk(level, under, surface.face())
			&& level.getFluidState(under.relative(surface.face())).isEmpty() && BlockChanges.mayChange(player, under))) {
			player.sendOverlayMessage(Component.translatable("inkmagic.surface.refused"));
			return;
		}
		List<InkworkEntity> nearby = near(level, surface), joined = joined(nearby, surface, stroke);
		if (!InkworkEntity.isWithin(joined, surface, stroke)) {
			player.sendOverlayMessage(Component.translatable("inkmagic.surface.far"));
			return;
		}
		AABB around = new AABB(surface.origin()).inflate(AROUND);
		if (joined.isEmpty() && nearby.stream().filter(inkwork -> inkwork.getBoundingBox().intersects(around)).count() >= MOST_NEARBY
			|| !InkworkEntity.canHold(joined, surface, stroke)) {
			player.sendOverlayMessage(Component.translatable("inkmagic.surface.full"));
			return;
		}
		if (InkItems.spendInk(player, inkFor(drawn))) {
			if (joined.isEmpty()) {
				level.addFreshEntity(InkworkEntity.start(level, surface, stroke, player));
			} else {
				joined.getFirst().draw(surface, stroke, continues, joined.subList(1, joined.size()), player);
			}
			level.playSound(null, player, SoundEvents.INK_SAC_USE, SoundSource.PLAYERS, 0.3F, 1.4F);
		}
	}

	public static void rub(ServerPlayer player, Surface surface, Stroke moved) {
		if (!holdsPen(player) || !canReach(player, surface, moved)) {
			return;
		}
		Stroke stroke = filled(moved);
		List<InkworkEntity> rubbed = near(player.level(), surface).stream().filter(inkwork -> inkwork.isNear(surface, stroke, RUBBER)).toList();
		if (!rubbed.isEmpty() && under(surface, stroke).stream().allMatch(under -> BlockChanges.mayChange(player, under))) {
			rubbed.forEach(inkwork -> inkwork.rub(surface, stroke, RUBBER));
		}
	}

	/** Runs on both sides. */
	private static InteractionResult wax(Player player, Level level, ItemStack honeycomb, BlockHitResult hit) {
		Surface surface = new Surface(hit.getBlockPos(), hit.getDirection());
		Stroke at = new Stroke(List.of(surface.toDot(hit.getLocation())));
		for (InkworkEntity inkwork : player.mayBuild() && !player.isSpectator() ? near(level, surface) : List.<InkworkEntity>of()) {
			if (!inkwork.isWaxed() && inkwork.isNear(surface, at, 0)) {
				if (player instanceof ServerPlayer owner && !BlockChanges.mayChange(owner, hit.getBlockPos())) {
					return InteractionResult.FAIL;
				}
				if (!level.isClientSide()) {
					inkwork.wax();
					honeycomb.consume(1, player);
					level.levelEvent(null, LevelEvent.PARTICLES_WAX_ON, hit.getBlockPos().relative(hit.getDirection()), 0);
					level.playSound(null, hit.getBlockPos(), SoundEvents.HONEYCOMB_WAX_ON, SoundSource.BLOCKS);
				}
				return InteractionResult.SUCCESS;
			}
		}
		return InteractionResult.PASS;
	}

	/**
	 * The drawings that a line is near, and any that lie inside or across those. A wide ring comes in pieces that are far from
	 * its heart, and is still meant to go around it.
	 */
	private static List<InkworkEntity> joined(List<InkworkEntity> nearby, Surface surface, Stroke stroke) {
		List<InkworkEntity> joined = new ArrayList<>(nearby.stream().filter(inkwork -> inkwork.isNear(surface, stroke, NEAR)).toList());
		for (int i = 0; i < joined.size(); i++) {
			AABB box = joined.get(i).getBoundingBox();
			nearby.stream().filter(inkwork -> !joined.contains(inkwork) && inkwork.getBoundingBox().intersects(box)).toList().forEach(joined::add);
		}
		return joined;
	}

	/** Every drawing on the same surface that could reach this far. */
	private static List<InkworkEntity> near(Level level, Surface surface) {
		return level.getEntitiesOfClass(InkworkEntity.class, new AABB(surface.origin()).inflate(REACHING), inkwork -> inkwork.isAlive() && inkwork.surface().isLevelWith(surface));
	}

	/** The space in front of its blocks that the ink of each drawing in or near this box takes up. */
	public static List<AABB> inkNear(ServerLevel level, AABB box) {
		return level.getEntitiesOfClass(InkworkEntity.class, box.inflate(REACHING)).stream().map(ink -> ink.getBoundingBox().move(ink.surface().out().scale(0.02))).toList();
	}

	private static Set<BlockPos> under(Surface surface, Stroke stroke) {
		return stroke.dots().stream().map(surface::under).collect(Collectors.toSet());
	}

	/** Whether all of a line is on the near side of the surface and within the player's reach. */
	private static boolean canReach(ServerPlayer player, Surface surface, Stroke stroke) {
		double reach = player.blockInteractionRange() + 1;
		return player.getEyePosition().subtract(surface.toWorld(stroke.dots().getFirst())).dot(surface.out()) > 0
			&& stroke.length() <= LONGEST
			&& stroke.dots().stream().allMatch(dot -> surface.toWorld(dot).distanceTo(player.getEyePosition()) <= reach)
			&& player.level().isLoaded(surface.origin());
	}

	private static Stroke filled(Stroke stroke) {
		List<Dot> dots = new ArrayList<>(stroke.dots().subList(0, 1));
		for (int i = 1; i < stroke.dots().size(); i++) {
			Dot a = stroke.dots().get(i - 1), b = stroke.dots().get(i);
			int steps = Math.clamp((int) Math.ceil(a.distanceTo(b) / FILLED), 1, 400);
			for (int s = 1; s <= steps; s++) {
				dots.add(new Dot(a.x() + (b.x() - a.x()) * s / steps, a.y() + (b.y() - a.y()) * s / steps));
			}
		}
		return new Stroke(dots);
	}
}
