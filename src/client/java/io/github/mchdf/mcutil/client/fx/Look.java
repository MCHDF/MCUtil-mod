package io.github.mchdf.mcutil.client.fx;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The light outside a room: one that comes from {@code to}, and what comes from above and from below everywhere. Each says how
 * bright a surface becomes in it, as on the screen: 1 is the block's own picture.
 */
public record Look(Vec3 to, Vector3f key, Vector3f above, Vector3f below) {
	/** @param to the direction the light comes from; the colours are written as {@code 0xRRGGBB} */
	public static Look of(Vec3 to, int key, double k, int above, int below) {
		return new Look(to.normalize(), rgb(key, k), rgb(above, 1), rgb(below, 1));
	}

	public static Vector3f rgb(int rgb, double k) {
		return new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f).mul((float) k);
	}

	/** The light on a surface that looks into this direction. */
	Vector3f on(Vector3d n, Vector3f to) {
		float up = (float) (n.y * .5 + .5);
		float lit = (float) Math.max(0, n.x * this.to.x + n.y * this.to.y + n.z * this.to.z);
		return to.set(below).lerp(above, up).fma(lit, key);
	}

	/** How much darker the game draws a side that looks into this direction. */
	static double shade(Vector3d n) {
		return n.x * n.x * .6 + n.z * n.z * .8 + n.y * n.y * (n.y > 0 ? 1 : .5);
	}
}
