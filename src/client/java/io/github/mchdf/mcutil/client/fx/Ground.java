package io.github.mchdf.mcutil.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Where the ground is, so sparks bounce and rings lie on what is really there. */
public final class Ground {
	private static final int DEEP = 12;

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
}
