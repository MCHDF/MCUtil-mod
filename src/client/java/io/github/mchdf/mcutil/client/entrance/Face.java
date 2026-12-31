package io.github.mchdf.mcutil.client.entrance;

import net.minecraft.world.phys.Vec3;

/**
 * The side of a {@link Cell} that is seen from inside, counted as in {@link Place}. {@code side} is the number the shaders
 * have for the surface it belongs to, and {@code u} and {@code v} its middle there: x and z on floor and ceiling, z and the
 * height on the left and right walls, x and the height on the others.
 */
record Face(Cell cell, int side, double u, double v, Vec3 out, double[] at, double[] spot, double[] light) {
	static final int FLOOR = 0;
	static final int CEILING = 1;
	static final int LEFT = 2;
	static final int RIGHT = 3;
	static final int BACK = 4;
	static final int FRONT = 5;

	static Face of(Cell cell, Place place) {
		Vec3 out = place.turned(cell.out().getUnitVec3());
		int side = cell.floor() ? FLOOR : cell.ceiling() ? CEILING : out.x > .5 ? LEFT : out.x < -.5 ? RIGHT : out.z > .5 ? BACK : FRONT;
		boolean flat = side <= CEILING;
		boolean across = side == LEFT || side == RIGHT;
		double u = across ? cell.z() : cell.x();
		double v = flat ? cell.z() : cell.y();
		double[] at = new double[12];
		double[] spot = new double[8];
		for (int i = 0; i < 4; i++) {
			double du = i == 1 || i == 2 ? .5 : -.5;
			double dv = i >= 2 ? .5 : -.5;
			at[i * 3] = cell.x() + out.x * .5 + (across ? 0 : du);
			at[i * 3 + 1] = cell.y() + out.y * .5 + (flat ? 0 : dv);
			at[i * 3 + 2] = cell.z() + out.z * .5 + (across ? du : flat ? dv : 0);
			spot[i * 2] = u + du;
			spot[i * 2 + 1] = v + dv;
		}
		return new Face(cell, side, u, v, out, at, spot, new double[2]);
	}

	boolean wall() {
		return side > CEILING;
	}

	/** The middle of the block. */
	Vec3 middle() {
		return new Vec3(cell.x(), cell.y(), cell.z());
	}
}
