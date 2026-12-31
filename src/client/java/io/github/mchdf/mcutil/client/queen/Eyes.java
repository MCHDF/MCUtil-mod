package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;

import net.minecraft.world.phys.Vec3;

/**
 * Somebody who looks into her room: where they look from and the directions of their picture, counted in the room's blocks as
 * {@link io.github.mchdf.mcutil.net.QueenActs} does.
 *
 * @param focal the cotangent of half the field of view, from top to bottom
 * @param aspect width against height
 * @param height the picture's height in pixels
 * @param first whether these are somebody's own eyes, not a camera behind them
 */
public record Eyes(Vec3 at, Vec3 right, Vec3 up, Vec3 ahead, double focal, double aspect, int height, boolean first) {
	/** How far away the nearest point is of a line that begins at p and is so long. */
	double from(Vec3 p, Vec3 way, double length) {
		return at.distanceTo(add(p, way, clamp(at.subtract(p).dot(way), 0, length)));
	}

	/** How large a pixel is on something one block away. */
	double pixel() {
		return 2 / (focal * height);
	}
}
