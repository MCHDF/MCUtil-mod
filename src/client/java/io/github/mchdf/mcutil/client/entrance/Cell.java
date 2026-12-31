package io.github.mchdf.mcutil.client.entrance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block of the room that can be seen from inside. Its middle is counted as in {@link Place}; {@code out} is the side it
 * shows, up for the floor, and {@code n} a number from 0 to 1 that is always the same for this block.
 */
record Cell(BlockPos pos, BlockState was, Direction out, double x, double y, double z, double n) {
	boolean floor() {
		return out == Direction.UP;
	}

	boolean ceiling() {
		return out == Direction.DOWN;
	}

	boolean wall() {
		return out.getAxis().isHorizontal();
	}

	/** Which block above the floor this is, the lowest of a wall being 0. */
	int row() {
		return (int) Math.floor(y);
	}

	/** How far it is from a place on the floor, heights not counted. */
	double from(double x, double z) {
		return Math.hypot(this.x - x, this.z - z);
	}

	/** Another number like {@code n}, for something else that should not go along with it. */
	double other(int k) {
		double v = n * 7919.13 * (k + 1) + k * .618;
		return v - Math.floor(v);
	}
}
