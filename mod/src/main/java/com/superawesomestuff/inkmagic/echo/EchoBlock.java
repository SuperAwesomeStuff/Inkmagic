package com.superawesomestuff.inkmagic.echo;

import com.superawesomestuff.inkmagic.Inkmagic;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Has the shape and the looks of a block that used to be there, and wears off. It's nothing but that: it drops nothing,
 * counts as no material and can't be moved, so the past can't be mined.
 */
public class EchoBlock extends BaseEntityBlock {
	/** About to wear off. */
	public static final BooleanProperty FADING = BooleanProperty.create("fading");
	/** In ticks: long enough to step off it. */
	private static final int FADES_FOR = 60;

	private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, Inkmagic.id("echo"));
	public static final EchoBlock ECHO = Registry.register(BuiltInRegistries.BLOCK, KEY, new EchoBlock(BlockBehaviour.Properties.of().setId(KEY)
		.strength(0.3F, 0).sound(BlockSoundSets.AMETHYST_BLOCK).noLootTable().noOcclusion().dynamicShape().pushReaction(PushReaction.IMMOVEABLE)
		.isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false)
		.isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos, box) -> false)));
	public static final BlockEntityType<EchoEntity> ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Inkmagic.id("echo"),
		FabricBlockEntityTypeBuilder.create(EchoEntity::new, ECHO).build());

	private EchoBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FADING, false));
	}

	public static void register() {
		Past.register();
	}

	/** Puts back what was there, or gives an echo more time. */
	public static boolean place(ServerLevel level, BlockPos pos, BlockState past, int ticks) {
		level.setBlockAndUpdate(pos, ECHO.defaultBlockState());
		if (!(level.getBlockEntity(pos) instanceof EchoEntity echo)) {
			return false;
		}
		echo.remember(past, level.getGameTime() + ticks);
		level.sendBlockUpdated(pos, echo.getBlockState(), echo.getBlockState(), Block.UPDATE_CLIENTS);
		level.scheduleTick(pos, ECHO, Math.max(1, ticks - FADES_FOR));
		return true;
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (level.getBlockEntity(pos) instanceof EchoEntity echo) {
			long left = echo.until() - level.getGameTime();
			if (left <= 0) {
				level.removeBlock(pos, false);
				return;
			}
			// More time than it had when this was planned means that it was renewed.
			if (left <= FADES_FOR && !state.getValue(FADING)) {
				level.setBlock(pos, state.setValue(FADING, true), UPDATE_CLIENTS);
			}
			level.scheduleTick(pos, this, (int) (left > FADES_FOR ? left - FADES_FOR : left));
		}
	}

	private static BlockState past(BlockGetter level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof EchoEntity echo ? echo.past() : EchoEntity.UNKNOWN;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return past(level, pos).getShape(level, pos, context);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return past(level, pos).getCollisionShape(level, pos, context);
	}

	/** The real block can go straight into its echo, so a wall can be built again along its own ghost. */
	@Override
	protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
		return context.getItemInHand().getItem() instanceof BlockItem item && past(context.getLevel(), context.getClickedPos()).is(item.getBlock());
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		return past(level, pos).getCloneItemStack(level, pos, includeData);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FADING);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new EchoEntity(pos, state);
	}
}
