package com.superawesomestuff.inkmagic.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.superawesomestuff.inkmagic.reading.Dot;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * The flat side of a wall, floor or ceiling that a drawing is on. Dots on it are in blocks from the corner of {@code origin},
 * with x to the right and y down for someone facing it.
 *
 * @param origin the block that the ink is on, not the air in front of it
 * @param face the side of the block that faces the ink
 */
public record Surface(BlockPos origin, Direction face) {
	public static final Codec<Surface> CODEC = RecordCodecBuilder.create(i -> i.group(
		BlockPos.CODEC.fieldOf("origin").forGetter(Surface::origin),
		Direction.CODEC.fieldOf("face").forGetter(Surface::face)
	).apply(i, Surface::new));
	public static final StreamCodec<ByteBuf, Surface> STREAM_CODEC = StreamCodec.composite(
		BlockPos.STREAM_CODEC, Surface::origin, Direction.STREAM_CODEC, Surface::face, Surface::new);

	public Vec3 out() {
		return this.face.getUnitVec3();
	}

	/** On floors and ceilings, down the drawing is south. */
	public Vec3 down() {
		return this.face.getAxis() == Direction.Axis.Y ? new Vec3(0, 0, 1) : new Vec3(0, -1, 0);
	}

	public Vec3 right() {
		return this.out().cross(this.down());
	}

	private Vec3 corner() {
		return Vec3.atCenterOf(this.origin).add(this.out().scale(0.5)).subtract(this.right().scale(0.5)).subtract(this.down().scale(0.5));
	}

	public Vec3 toWorld(Dot dot) {
		return this.corner().add(this.right().scale(dot.x())).add(this.down().scale(dot.y()));
	}

	public Dot toDot(Vec3 point) {
		Vec3 from = point.subtract(this.corner());
		return new Dot((float) from.dot(this.right()), (float) from.dot(this.down()));
	}

	/** Whether a drawing that starts on the other block can be part of one on this surface. */
	public boolean isLevelWith(Surface other) {
		return this.face == other.face && this.origin.get(this.face.getAxis()) == other.origin.get(this.face.getAxis());
	}

	/** The block that holds this part of the ink. */
	public BlockPos under(Dot dot) {
		return BlockPos.containing(this.toWorld(dot).subtract(this.out().scale(0.5)));
	}
}
