package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Image;
import java.util.ArrayList;
import java.util.List;

/**
 * One flat side of a model: a corner {@code p}, the edges {@code a} and {@code b} along the width and height of its
 * piece {@code u v w h} of the picture, and the way {@code n} it faces.
 */
record Face(double px, double py, double pz, double ax, double ay, double az, double bx, double by, double bz,
		double nx, double ny, double nz, int u, int v, int w, int h) {

	/** A box as the game's models have them: {@code u v} is where its unfolded picture begins. */
	static List<Face> box(int u, int v, double x, double y, double z, int w, int h, int d) {
		return box(u, v, x, y, z, w, h, d, 0, false);
	}

	/** The same, larger by {@code grow} on every side, or with its picture mirrored. */
	static List<Face> box(int u, int v, double x, double y, double z, int w, int h, int d, double grow, boolean mirror) {
		double left = x - grow;
		double right = x + w + grow;
		double y0 = y - grow;
		double y1 = y + h + grow;
		double z0 = z - grow;
		double z1 = z + d + grow;
		double x0 = mirror ? right : left;
		double x1 = mirror ? left : right;
		int side = mirror ? -1 : 1;
		double wide = x1 - x0;
		double high = y1 - y0;
		double deep = z1 - z0;
		return List.of(
				new Face(x0, y0, z0, wide, 0, 0, 0, high, 0, 0, 0, -1, u + d, v + d, w, h),
				new Face(x1, y0, z1, -wide, 0, 0, 0, high, 0, 0, 0, 1, u + d + w + d, v + d, w, h),
				new Face(x0, y0, z1, 0, 0, -deep, 0, high, 0, -side, 0, 0, u, v + d, d, h),
				new Face(x1, y0, z0, 0, 0, deep, 0, high, 0, side, 0, 0, u + d + w, v + d, d, h),
				new Face(x0, y0, z1, wide, 0, 0, 0, 0, -deep, 0, -1, 0, u + d, v, w, d),
				new Face(x0, y1, z1, wide, 0, 0, 0, 0, -deep, 0, 1, 0, u + d + w, v, w, d));
	}

	/** An item's picture made one pixel thick, as items look in the hand. It stands on y 0, z 8 is its middle. */
	static List<Face> slab(Image picture) {
		int w = picture.width();
		int h = picture.height();
		List<Face> out = new ArrayList<>();
		out.add(new Face(0, h, 8.5, w, 0, 0, 0, -h, 0, 0, 0, 1, 0, 0, w, h));
		out.add(new Face(0, h, 7.5, w, 0, 0, 0, -h, 0, 0, 0, -1, 0, 0, w, h));
		for (int j = 0; j < h; j++) {
			for (int i = 0; i < w; i++) {
				if (!solid(picture, i, j)) {
					continue;
				}
				int y = h - j;
				if (!solid(picture, i - 1, j)) {
					out.add(new Face(i, y, 7.5, 0, 0, 1, 0, -1, 0, -1, 0, 0, i, j, 1, 1));
				}
				if (!solid(picture, i + 1, j)) {
					out.add(new Face(i + 1, y, 7.5, 0, 0, 1, 0, -1, 0, 1, 0, 0, i, j, 1, 1));
				}
				if (!solid(picture, i, j - 1)) {
					out.add(new Face(i, y, 7.5, 1, 0, 0, 0, 0, 1, 0, 1, 0, i, j, 1, 1));
				}
				if (!solid(picture, i, j + 1)) {
					out.add(new Face(i, y - 1, 7.5, 1, 0, 0, 0, 0, 1, 0, -1, 0, i, j, 1, 1));
				}
			}
		}
		return out;
	}

	private static boolean solid(Image picture, int x, int y) {
		return picture.at(x, y) >>> 24 >= Surface.SOLID;
	}
}
