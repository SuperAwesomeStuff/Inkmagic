package com.superawesomestuff.inkmagic.surface;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Stroke;
import java.util.ArrayList;
import java.util.List;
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
	private static final int MOST_RUBS = 64;
	/** Lines this close to a drawing on the same surface, in blocks, belong to it. */
	private static final float NEAR = 0.75F;
	private static final int MOST_NEARBY = 24;
	/** Blocks take rougher lines than paper: this much line costs as much ink as one page width. */
	private static final float BLOCKS_FOR_A_PAGE = 2;
	/** A fast hand leaves dots far apart. They are filled in to this distance, so that rubbing and broken blocks can take part of a line. */
	private static final float FILLED = 0.1F;

	private Surfaces() {
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(PenStroke.TYPE, PenStroke.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ShowInkwork.TYPE, ShowInkwork.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PenStroke.TYPE, (packet, context) -> {
			if (packet.rubs()) {
				rub(context.player(), packet.surface(), packet.stroke());
			} else {
				draw(context.player(), packet.surface(), packet.stroke());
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

	/** The client says where the line went. Everything about it is checked here. */
	public static void draw(ServerPlayer player, Surface surface, Stroke drawn) {
		Stroke stroke = filled(drawn);
		ServerLevel level = player.level();
		if (drawn.dots().size() < 2 || !canReach(player, surface, stroke)
			|| !stroke.dots().stream().map(surface::under).distinct().allMatch(under -> holdsInk(level, under, surface.face()) && level.getFluidState(under.relative(surface.face())).isEmpty())) {
			return;
		}
		List<InkworkEntity> nearby = near(level, surface, 8), joined = nearby.stream().filter(inkwork -> inkwork.isNear(surface, stroke, NEAR)).toList();
		if (joined.isEmpty() && nearby.size() >= MOST_NEARBY || !InkworkEntity.canHold(joined, surface, stroke)) {
			player.sendOverlayMessage(Component.translatable("inkmagic.surface.full"));
			return;
		}
		if (InkItems.spendInk(player, inkFor(drawn))) {
			if (joined.isEmpty()) {
				level.addFreshEntity(InkworkEntity.start(level, surface, stroke, player));
			} else {
				joined.getFirst().draw(surface, stroke, joined.subList(1, joined.size()), player);
			}
			level.playSound(null, player, SoundEvents.INK_SAC_USE, SoundSource.PLAYERS, 0.3F, 1.4F);
		}
	}

	public static void rub(ServerPlayer player, Surface surface, Stroke stroke) {
		if (stroke.dots().size() <= MOST_RUBS && canReach(player, surface, stroke)) {
			for (InkworkEntity inkwork : near(player.level(), surface, 8)) {
				inkwork.rub(surface, stroke, RUBBER);
			}
		}
	}

	/** Runs on both sides. */
	private static InteractionResult wax(Player player, Level level, ItemStack honeycomb, BlockHitResult hit) {
		Surface surface = new Surface(hit.getBlockPos(), hit.getDirection());
		Stroke at = new Stroke(List.of(surface.toDot(hit.getLocation())));
		for (InkworkEntity inkwork : player.mayBuild() && !player.isSpectator() && level.mayInteract(player, hit.getBlockPos()) ? near(level, surface, 8) : List.<InkworkEntity>of()) {
			if (!inkwork.isWaxed() && inkwork.isNear(surface, at, 0)) {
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

	private static List<InkworkEntity> near(Level level, Surface surface, double distance) {
		return level.getEntitiesOfClass(InkworkEntity.class, new AABB(surface.origin()).inflate(distance), inkwork -> inkwork.isAlive() && inkwork.surface().isLevelWith(surface));
	}

	private static boolean canReach(ServerPlayer player, Surface surface, Stroke stroke) {
		double reach = player.blockInteractionRange() + 1;
		return holdsPen(player)
			&& player.getEyePosition().subtract(surface.toWorld(stroke.dots().getFirst())).dot(surface.out()) > 0
			&& stroke.dots().stream().allMatch(dot -> surface.toWorld(dot).distanceTo(player.getEyePosition()) <= reach)
			&& stroke.dots().stream().map(surface::under).distinct().allMatch(under -> player.level().isLoaded(under) && player.level().mayInteract(player, under));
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
