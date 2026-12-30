package io.github.mchdf.mcutil.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Where the ground and the walls are, so sparks bounce, and rings lie and stand, on what is really there. */
public final class Ground {
	private static final int DEEP = 12;
	private static final double BEFORE = .25;

	private Ground() {
	}

	/** The height of the first ground at or below this place, or the lowest place looked at if there is none. */
	public static double below(Vec3 at) {
		Level level = Minecraft.getInstance().level;
		if (level == null) {
			return at.y;
		}
		BlockPos.MutableBlockPos pos = BlockPos.containing(at).mutable();
		for (int i = 0; i < DEEP; i++, pos.move(Direction.DOWN)) {
			VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
			if (!shape.isEmpty() && pos.getY() + shape.max(Direction.Axis.Y) <= at.y + .3) {
				return pos.getY() + shape.max(Direction.Axis.Y);
			}
		}
		return at.y - DEEP;
	}

	/** How many blocks there are from a place in a direction to just before the first wall, at most this many. */
	public static double free(Vec3 from, Vec3 way, double most) {
		return Math.max(0, wall(from, way, most + BEFORE) - BEFORE);
	}

	/** How many blocks there are from a place in a direction to the first wall itself, at most this many. */
	public static double wall(Vec3 from, Vec3 way, double most) {
		Level level = Minecraft.getInstance().level;
		if (level == null) {
			return most;
		}
		Vec3 end = Maths.add(from, way, most);
		return level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getLocation()
				.distanceTo(from);
	}
}
