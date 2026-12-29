package io.github.mchdf.mcutil.client.fx;

import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Images;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3d;

/** A solid thing made of flat faces with places in a picture, measured in sixteenths of a block. */
public record Shape(List<Face> faces) {
	private static final Map<String, Shape> SLABS = new HashMap<>();

	/** A corner, the two edges from there, the way it faces, and its place in the picture in pixels. */
	public record Face(double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz,
			double nx, double ny, double nz, double left, double top, double w, double h) {
		void corner(int i, Vector3d to) {
			double a = i == 1 || i == 2 ? 1 : 0;
			double b = i >= 2 ? 1 : 0;
			to.set(x + ax * a + bx * b, y + ay * a + by * b, z + az * a + bz * b);
		}

		double u(int i) {
			return left + (i == 1 || i == 2 ? w : 0);
		}

		double v(int i) {
			return top + (i >= 2 ? h : 0);
		}
	}

	/** A picture made one sixteenth thick, sixteen sixteenths wide whatever its resolution. */
	public static Shape slab(String picture) {
		return SLABS.computeIfAbsent(picture, key -> slab(Images.get(key)));
	}

	static void forget() {
		SLABS.clear();
	}

	private static Shape slab(Image image) {
		int n = image.width();
		double k = 16.0 / n;
		List<Face> out = new ArrayList<>();
		out.add(new Face(0, 16, 8.5, 16, 0, 0, 0, -16, 0, 0, 0, 1, 0, 0, n, n));
		out.add(new Face(0, 16, 7.5, 16, 0, 0, 0, -16, 0, 0, 0, -1, 0, 0, n, n));
		for (int j = 0; j < image.height(); j++) {
			for (int i = 0; i < n; i++) {
				if (clear(image, i, j)) {
					continue;
				}
				double x = i * k;
				double y = 16 - j * k;
				if (clear(image, i - 1, j)) {
					out.add(new Face(x, y, 7.5, 0, 0, 1, 0, -k, 0, -1, 0, 0, i, j, 1, 1));
				}
				if (clear(image, i + 1, j)) {
					out.add(new Face(x + k, y, 7.5, 0, 0, 1, 0, -k, 0, 1, 0, 0, i, j, 1, 1));
				}
				if (clear(image, i, j - 1)) {
					out.add(new Face(x, y, 7.5, k, 0, 0, 0, 0, 1, 0, 1, 0, i, j, 1, 1));
				}
				if (clear(image, i, j + 1)) {
					out.add(new Face(x, y - k, 7.5, k, 0, 0, 0, 0, 1, 0, -1, 0, i, j, 1, 1));
				}
			}
		}
		return new Shape(out);
	}

	private static boolean clear(Image image, int x, int y) {
		return image.at(x, y) >>> 24 == 0;
	}

	/** A box with the game's usual layout of its six sides in the picture, starting at u, v. */
	public static Shape box(double u, double v, double x, double y, double z, double w, double h, double d) {
		double x1 = x + w;
		double y1 = y + h;
		double z1 = z + d;
		return new Shape(List.of(
				new Face(x, y, z, w, 0, 0, 0, h, 0, 0, 0, -1, u + d, v + d, w, h),
				new Face(x1, y, z1, -w, 0, 0, 0, h, 0, 0, 0, 1, u + d + w + d, v + d, w, h),
				new Face(x, y, z1, 0, 0, -d, 0, h, 0, -1, 0, 0, u, v + d, d, h),
				new Face(x1, y, z, 0, 0, d, 0, h, 0, 1, 0, 0, u + d + w, v + d, d, h),
				new Face(x, y, z1, w, 0, 0, 0, 0, -d, 0, -1, 0, u + d, v, w, d),
				new Face(x, y1, z1, w, 0, 0, 0, 0, -d, 0, 1, 0, u + d + w, v, w, d)));
	}
}
