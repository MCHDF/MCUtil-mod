package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Image;
import java.util.Arrays;
import java.util.List;

/**
 * A small picture with depth: boxes and items one pixel thick are painted on it, lit from the stall's two lanterns.
 * Done here and not by the game's own item and entity drawing because of that light, and because the goods tumble
 * through the air and the merchant bows, neither of which those can do inside a window.
 */
final class Surface {
	/** A pixel of a texture counts from this alpha on. */
	static final int SOLID = 26;

	private static final double AMBIENT = .42;
	/** The lanterns left and right and a little from the front: the direction, then the strength. */
	private static final double[][] LIGHTS = {light(-1, -.45, .75, .62), light(1, -.45, .75, .62), light(0, .8, 1, .2)};

	/** How a thing is lit: {@code dim} below 1 for one that cannot be bought. {@code shine} is a colour or 0. */
	record Light(double gain, double dim, int shine, double at) {
		static final Light PLAIN = new Light(1, 1, 0, 0);
	}

	final Picture picture;
	/** Pixels of the surface to one of the window's. */
	final double scale;
	private final float[] depth;

	/** {@code width} and {@code height} are in the window's pixels. */
	Surface(int width, int height, double scale) {
		this.scale = scale;
		picture = new Picture((int) Math.ceil(width * scale), (int) Math.ceil(height * scale));
		depth = new float[picture.pixels.argb.length];
	}

	private static double[] light(double x, double y, double z, double strength) {
		double length = Math.sqrt(x * x + y * y + z * z);
		return new double[] {x / length, y / length, z / length, strength};
	}

	void clear() {
		picture.redraw();
		Arrays.fill(depth, -1e9f);
	}

	/**
	 * Paints a model. {@code sheet} is the width of the picture its faces were written for; the actual one may be finer.
	 * A {@code closed} model is only ever seen from outside, so its far sides are left out.
	 */
	void paint(Pose pose, Image picture, int sheet, List<Face> faces, boolean closed, Light light) {
		for (int i = 0; i < faces.size(); i++) {
			paint(pose, picture, (double) picture.width() / sheet, sheet, faces.get(i), closed, light);
		}
	}

	private void paint(Pose m, Image texture, double fine, int sheet, Face face, boolean closed, Light light) {
		double nx = m.xx * face.nx() + m.xy * face.ny() + m.xz * face.nz();
		double ny = m.yx * face.nx() + m.yy * face.ny() + m.yz * face.nz();
		double nz = m.zx * face.nx() + m.zy * face.ny() + m.zz * face.nz();
		double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (nz <= 0) {
			if (closed) {
				return;
			}
			length = -length;
		}
		double ax = m.xx * face.ax() + m.xy * face.ay() + m.xz * face.az();
		double ay = m.yx * face.ax() + m.yy * face.ay() + m.yz * face.az();
		double az = m.zx * face.ax() + m.zy * face.ay() + m.zz * face.az();
		double bx = m.xx * face.bx() + m.xy * face.by() + m.xz * face.bz();
		double by = m.yx * face.bx() + m.yy * face.by() + m.yz * face.bz();
		double bz = m.zx * face.bx() + m.zy * face.by() + m.zz * face.bz();
		double ox = m.xx * face.px() + m.xy * face.py() + m.xz * face.pz() + m.x;
		double oy = m.yx * face.px() + m.yy * face.py() + m.yz * face.pz() + m.y;
		double oz = m.zx * face.px() + m.zy * face.py() + m.zz * face.pz() + m.z;
		double det = ax * by - ay * bx;
		if (Math.abs(det) < 1e-3) {
			return;
		}
		double sum = AMBIENT;
		for (double[] lamp : LIGHTS) {
			sum += lamp[3] * Math.max(0, (lamp[0] * nx + lamp[1] * ny + lamp[2] * nz) / length);
		}
		double lit = Math.min(1.15, sum * light.gain) * light.dim;
		double red = lit * 1.04;
		double green = lit * .95;
		double blue = lit * .86;

		int width = picture.pixels.width;
		int[] out = picture.pixels.argb;
		int top = Math.max(0, (int) Math.floor(oy + Math.min(0, ay) + Math.min(0, by)));
		int bottom = Math.min(picture.pixels.height - 1, (int) Math.ceil(oy + Math.max(0, ay) + Math.max(0, by)));
		int left = Math.max(0, (int) Math.floor(ox + Math.min(0, ax) + Math.min(0, bx)));
		int right = Math.min(width - 1, (int) Math.ceil(ox + Math.max(0, ax) + Math.max(0, bx)));
		// How far along both edges a pixel lies, and how much that changes from one pixel to the next in a row.
		double stepS = by / det;
		double stepT = -ay / det;
		for (int y = top; y <= bottom; y++) {
			double qx = left + .5 - ox;
			double qy = y + .5 - oy;
			double s = (qx * by - qy * bx) / det;
			double t = (ax * qy - ay * qx) / det;
			for (int x = left; x <= right; x++, s += stepS, t += stepT) {
				if (s < 0 || t < 0 || s >= 1 || t >= 1) {
					continue;
				}
				double z = oz + s * az + t * bz;
				int at = y * width + x;
				if (z <= depth[at]) {
					continue;
				}
				double u = face.u() + s * face.w();
				double v = face.v() + t * face.h();
				int color = texture.at((int) (u * fine), (int) (v * fine));
				if (color >>> 24 < SOLID) {
					continue;
				}
				double r = (color >> 16 & 0xFF) * red;
				double g = (color >> 8 & 0xFF) * green;
				double b = (color & 0xFF) * blue;
				if (light.shine != 0) {
					// A light in the colour of the tier runs over the weapon, as in the hand.
					double near = .8 * (1 - Math.abs(((int) u + (int) v) / (2. * sheet - 2) - light.at) / .14);
					if (near > 0) {
						r += (light.shine >> 16 & 0xFF) * near;
						g += (light.shine >> 8 & 0xFF) * near;
						b += (light.shine & 0xFF) * near;
					}
				}
				depth[at] = (float) z;
				out[at] = 0xFF000000 | (int) Math.min(255, r) << 16 | (int) Math.min(255, g) << 8 | (int) Math.min(255, b);
			}
		}
	}
}
