package com.superawesomestuff.inkmagic.mixin;

import com.superawesomestuff.inkmagic.echo.Past;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The one place that every change to a block goes through: players, explosions, fire, pistons and commands. */
@Mixin(LevelChunk.class)
public class LevelChunkMixin {
	@Shadow
	@Final
	private Level level;

	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void inkmagic$remember(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> old) {
		if (old.getReturnValue() != null && this.level instanceof ServerLevel server) {
			Past.changed(server, pos, old.getReturnValue(), state);
		}
	}
}
