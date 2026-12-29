package io.github.mchdf.mcutil.client.fx;

/**
 * A colour as light: linear, so 1 is an ordinary bright surface and 5 is something that dazzles. {@code a} is how much
 * of an effect is there; for looks that darken it is also how much they cover.
 */
public record Light(float r, float g, float b, float a) {
	public static final Light NONE = new Light(0, 0, 0, 0);

	/** A colour written as on a screen, {@code 0xFFB43C}, made {@code k} times as strong. */
	public static Light of(int rgb, double k) {
		return rgb(linear(rgb >> 16) * k, linear(rgb >> 8) * k, linear(rgb) * k);
	}

	public static Light rgb(double r, double g, double b) {
		return new Light((float) r, (float) g, (float) b, 1);
	}

	private static double linear(int channel) {
		return Math.pow((channel & 255) / 255.0, 2.2);
	}

	/** The same light, this much of it there. */
	public Light fade(double a) {
		return new Light(r, g, b, (float) a);
	}

	/** Stronger or weaker light, as much there as before. */
	public Light times(double k) {
		return new Light((float) (r * k), (float) (g * k), (float) (b * k), a);
	}

	public Light mix(Light to, double t) {
		return new Light((float) (r + (to.r - r) * t), (float) (g + (to.g - g) * t), (float) (b + (to.b - b) * t), (float) (a + (to.a - a) * t));
	}

	float strongest() {
		return Math.max(r, Math.max(g, b));
	}
}
