package com.superawesomestuff.inkmagic.gametest;

import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.surface.Surface;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/** Drawing on the sides of blocks. */
public class SurfaceTests {
	@GameTest
	public void dotsKeepTheirPlaceOnEveryFace(GameTestHelper helper) {
		BlockPos block = new BlockPos(-3, 70, 12);
		for (Direction face : Direction.values()) {
			Surface surface = new Surface(block, face);
			Dot dot = new Dot(0.25F, 0.75F);
			Vec3 point = surface.toWorld(dot);
			helper.assertTrue(surface.toDot(point).distanceTo(dot) < 1e-4, face + ": " + dot + " became " + surface.toDot(point));
			helper.assertTrue(surface.under(dot).equals(block), face + ": the ink should be on the block");
			helper.assertTrue(Math.abs(point.subtract(Vec3.atCenterOf(block)).dot(surface.out()) - 0.5) < 1e-6, face + ": the ink should be on the side");
			// For a reader, right and down make a turn that points into the surface. The other way round is a mirror image.
			helper.assertTrue(surface.right().cross(surface.down()).distanceTo(surface.out().scale(-1)) < 1e-6, face + ": the drawing is mirrored");
		}
		helper.succeed();
	}

	@GameTest
	public void aDrawingCanCrossBlocksButNotSteps(GameTestHelper helper) {
		Surface surface = new Surface(new BlockPos(0, 64, 0), Direction.UP);
		helper.assertTrue(surface.under(new Dot(1.5F, 0.5F)).equals(new BlockPos(1, 64, 0)), "Right on a floor is east");
		helper.assertTrue(new Surface(new BlockPos(0, 64, 0), Direction.SOUTH).under(new Dot(1.5F, 1.5F)).equals(new BlockPos(1, 63, 0)), "Right on a wall facing south is east, and down is down");
		helper.assertTrue(surface.isLevelWith(new Surface(new BlockPos(5, 64, -3), Direction.UP)), "The same floor");
		helper.assertTrue(!surface.isLevelWith(new Surface(new BlockPos(1, 65, 0), Direction.UP)), "A step up is another surface");
		helper.assertTrue(!surface.isLevelWith(new Surface(new BlockPos(0, 64, 0), Direction.DOWN)), "The ceiling below is another surface");
		helper.succeed();
	}
}
