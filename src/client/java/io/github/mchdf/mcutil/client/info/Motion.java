package io.github.mchdf.mcutil.client.info;

/** The small sums the card moves by. */
final class Motion {
	private Motion() {
	}

	/** From 0 at {@code start} to 1 after {@code time}. */
	static double span(double t, double start, double time) {
		return Math.clamp((t - start) / time, 0, 1);
	}

	/** Fast at first and slow at the end. */
	static double out(double u) {
		return 1 - Math.pow(1 - u, 3);
	}

	/** Goes a little past its end and comes back, the farther the greater {@code pull} is. */
	static double spring(double u, double pull) {
		return u <= 0 ? 0 : u >= 1 ? 1 : 1 + (pull + 1) * Math.pow(u - 1, 3) + pull * Math.pow(u - 1, 2);
	}

	static double lerp(double from, double to, double u) {
		return from + (to - from) * u;
	}

	/** The same number from 0 to 1 for the same {@code n}. */
	static double hash(double n) {
		double wild = Math.sin(n * 127.1) * 43758.5453;
		return wild - Math.floor(wild);
	}
}
