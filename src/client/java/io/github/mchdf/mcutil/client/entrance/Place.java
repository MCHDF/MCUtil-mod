package io.github.mchdf.mcutil.client.entrance;

import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.net.Wire;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * The room a boss appears in, counted from where it will stand: x to the right as seen from the doorway the party came in
 * through, y up from the floor, and z towards that doorway. So a scene is written once and fits every room, whichever way
 * the party came.
 */
final class Place {
	final Vec3 spot;
	/** The direction to the doorway, and to the right of whoever stands in it and looks at the boss. */
	final Direction ahead;
	final Direction right;
	/** The game's yaw of somebody who looks at the doorway, in degrees. */
	final float yaw;
	/** Where the walls are, their inner sides: behind the boss and on the left less than 0, before it and on the right more. */
	final double back;
	final double front;
	final double left;
	final double rightWall;
	/** The height of the ceiling above the floor. */
	final double top;
	final BlockPos low;
	final BlockPos high;

	Place(Wire.Entrance said) {
		low = new BlockPos(said.roomX(), said.roomY(), said.roomZ());
		high = low.offset(said.size() - 1, said.height() - 1, said.size() - 1);
		spot = new Vec3(said.x(), said.y(), said.z());
		ahead = Direction.getApproximateNearest(said.towardX(), 0, said.towardZ());
		right = ahead.getCounterClockWise();
		yaw = ahead.toYRot();
		front = reach(ahead);
		back = -reach(ahead.getOpposite());
		rightWall = reach(right);
		left = -reach(right.getOpposite());
		top = high.getY() - spot.y;
	}

	private double reach(Direction way) {
		return switch (way) {
			case EAST -> high.getX() - spot.x;
			case WEST -> spot.x - low.getX() - 1;
			case SOUTH -> high.getZ() - spot.z;
			case NORTH -> spot.z - low.getZ() - 1;
			default -> 0;
		};
	}

	/** A place in the world. */
	Vec3 at(double x, double y, double z) {
		return spot.add(x * right.getStepX() + z * ahead.getStepX(), y, x * right.getStepZ() + z * ahead.getStepZ());
	}

	/** A direction in the world. */
	Vec3 way(double x, double y, double z) {
		return new Vec3(x * right.getStepX() + z * ahead.getStepX(), y, x * right.getStepZ() + z * ahead.getStepZ());
	}

	/** Where a place in the world is, counted as in {@link #at}. */
	Vec3 here(Vec3 p) {
		double x = p.x - spot.x;
		double z = p.z - spot.z;
		return new Vec3(x * right.getStepX() + z * right.getStepZ(), p.y - spot.y, x * ahead.getStepX() + z * ahead.getStepZ());
	}

	/** A direction of the world, counted as in {@link #at}. */
	Vec3 turned(Vec3 way) {
		return new Vec3(way.x * right.getStepX() + way.z * right.getStepZ(), way.y, way.x * ahead.getStepX() + way.z * ahead.getStepZ());
	}

	/** What makes directions of the world into those of the room. */
	Matrix4d turned() {
		return new Matrix4d(right.getStepX(), 0, ahead.getStepX(), 0, 0, 1, 0, 0, right.getStepZ(), 0, ahead.getStepZ(), 0, 0, 0, 0, 1);
	}

	/** Puts a thing there, turned as the room is; from here on its measures are blocks. */
	Matrix4d frame(double x, double y, double z) {
		Vec3 p = at(x, y, z);
		return new Matrix4d().translate(p.x, p.y, p.z).rotateY(Math.atan2(ahead.getStepX(), ahead.getStepZ()));
	}

	/**
	 * The same for a thing on a wall: 0 the left one, 1 the right one, 2 the one behind the boss, 3 the one with the doorway;
	 * {@code along} is from 0 to 1, from the left or from behind. z points into the room.
	 */
	Matrix4d wall(int side, double along, double y) {
		double x = Maths.lerp(left, rightWall, along);
		double z = Maths.lerp(back, front, along);
		return switch (side) {
			case 0 -> frame(left, y, z).rotateY(Math.PI / 2);
			case 1 -> frame(rightWall, y, z).rotateY(-Math.PI / 2);
			case 2 -> frame(x, y, back);
			default -> frame(x, y, front).rotateY(Math.PI);
		};
	}

	/** The nearest block inside the room's walls, where the light is that falls on them. */
	BlockPos inside(double x, double y, double z) {
		return new BlockPos((int) Maths.clamp(Math.floor(x), low.getX() + 1, high.getX() - 1), (int) Maths.clamp(Math.floor(y), low.getY() + 1, high.getY() - 1),
				(int) Maths.clamp(Math.floor(z), low.getZ() + 1, high.getZ() - 1));
	}
}
