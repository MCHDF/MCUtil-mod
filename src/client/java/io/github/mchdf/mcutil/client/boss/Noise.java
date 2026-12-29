package io.github.mchdf.mcutil.client.boss;

/** Chance that is the same every time, so a picture can be painted anew without its grain jumping about. */
final class Noise {
	private Noise() {
	}

	/** A number from 0 up to 1 that always belongs to this place. */
	static double rnd(int x, int y) {
		int n = x * 374761393 + y * 668265263;
		n = (n ^ n >>> 13) * 1274126177;
		return ((n ^ n >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
	}

	static double rnd(int x) {
		return rnd(x, 0);
	}

	/** The same, but changing smoothly along {@code x} and {@code y}. */
	static double soft(double x, double y) {
		int i = floor(x);
		int j = floor(y);
		double u = x - i;
		double v = y - j;
		double s = u * u * (3 - 2 * u);
		double t = v * v * (3 - 2 * v);
		return (rnd(i, j) * (1 - s) + rnd(i + 1, j) * s) * (1 - t) + (rnd(i, j + 1) * (1 - s) + rnd(i + 1, j + 1) * s) * t;
	}

	static int floor(double value) {
		return (int) Math.floor(value);
	}

	static int round(double value) {
		return (int) Math.floor(value + .5);
	}
}
