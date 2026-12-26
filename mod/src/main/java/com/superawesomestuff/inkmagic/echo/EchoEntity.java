package com.superawesomestuff.inkmagic.echo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** What an echo is of, and until when. */
public class EchoEntity extends BlockEntity {
	static final BlockState UNKNOWN = Blocks.GLASS.defaultBlockState();

	private BlockState past = UNKNOWN;
	private long until;

	public EchoEntity(BlockPos pos, BlockState state) {
		super(EchoBlock.ENTITY, pos, state);
	}

	public BlockState past() {
		return this.past;
	}

	/** In the game time of its world. */
	long until() {
		return this.until;
	}

	void remember(BlockState past, long until) {
		this.past = past;
		this.until = until;
		this.setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.past = input.read("past", BlockState.CODEC).orElse(UNKNOWN);
		this.until = input.getLongOr("until", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("past", BlockState.CODEC, this.past);
		output.putLong("until", this.until);
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		return this.saveCustomOnly(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
