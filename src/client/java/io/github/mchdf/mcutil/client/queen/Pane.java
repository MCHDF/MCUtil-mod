package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A flat piece with four corners.
 *
 * @param corner one of them, and {@code a} and {@code b} the two edges from there
 * @param n where it faces
 */
record Pane(Vec3 corner, Vec3 a, Vec3 b, Vec3 n) {
	/** The sides of a box. North is away from the doorway and east to the right, however the room is turned in the world. */
	static final List<Direction> SIDES = List.of(Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN);

	static Pane about(Vec3 middle, Vec3 a, Vec3 b, Vec3 n) {
		return new Pane(add(add(middle, a, -.5), b, -.5), a, b, n);
	}

	/**
	 * A side of a box as one sees it from outside: from its upper left corner to the right, and down. Its top and its bottom are seen from
	 * the south.
	 */
	static Pane of(AABB box, Direction side) {
		Vec3 size = new Vec3(box.getXsize(), box.getYsize(), box.getZsize());
		Vec3 n = side.getUnitVec3();
		Vec3 down = side.getAxis().isVertical() ? new Vec3(0, 0, n.y) : new Vec3(0, -1, 0);
		return about(add(box.getCenter(), n.multiply(size), .5), n.cross(down).multiply(size), down.multiply(size), n);
	}

	/** How far along {@code a} a place on it is, 0 to 1. */
	double alongA(Vec3 p) {
		return p.subtract(corner).dot(a) / a.lengthSqr();
	}

	double alongB(Vec3 p) {
		return p.subtract(corner).dot(b) / b.lengthSqr();
	}
}
