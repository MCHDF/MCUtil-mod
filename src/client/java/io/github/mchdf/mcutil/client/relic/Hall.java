package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Maths;
import net.minecraft.world.phys.Vec3;

/** How much room there is around somebody up to the walls, the floor and the ceiling, as a box along the axes. */
record Hall(Vec3 low, Vec3 high) {
	private static final double MOST = 20;
	/** It is looked for side by side at these distances, so that a pillar is not taken for the wall. */
	private static final double[] ASIDE = {0, -1.3, 1.3};

	static Hall around(Vec3 eye) {
		return new Hall(eye.subtract(free(eye, -1, 0, 0), free(eye, 0, -1, 0), free(eye, 0, 0, -1)),
				eye.add(free(eye, 1, 0, 0), free(eye, 0, 1, 0), free(eye, 0, 0, 1)));
	}

	private static double free(Vec3 eye, int x, int y, int z) {
		double most = 0;
		for (double aside : ASIDE) {
			// Sideways for the walls, and to the east for the floor and the ceiling.
			most = Math.max(most, Ground.wall(eye.add(x == 0 ? aside : 0, 0, x == 0 ? 0 : aside), new Vec3(x, y, z), MOST));
		}
		return most;
	}

	/** This place moved along an axis onto the side of the box that lies that way. */
	Vec3 side(Vec3 at, Vec3 way) {
		return new Vec3(way.x == 0 ? at.x : way.x > 0 ? high.x : low.x, way.y == 0 ? at.y : way.y > 0 ? high.y : low.y,
				way.z == 0 ? at.z : way.z > 0 ? high.z : low.z);
	}

	/** A place in it, each number saying from 0 to 1 how far from the low side to the high one. */
	Vec3 at(double x, double y, double z) {
		return new Vec3(Maths.lerp(low.x, high.x, x), Maths.lerp(low.y, high.y, y), Maths.lerp(low.z, high.z, z));
	}

	/** From one side to the other along this axis. */
	double along(Vec3 way) {
		return Math.abs(high.subtract(low).dot(way));
	}
}
