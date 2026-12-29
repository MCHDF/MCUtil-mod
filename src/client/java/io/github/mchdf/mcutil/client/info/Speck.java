package io.github.mchdf.mcutil.client.info;

import io.github.mchdf.mcutil.client.pixel.Pixels;

/**
 * A mote in the air of the card or, with {@code spark}, a bit of light that bursts from a step. It starts at
 * {@code birth} seconds and flies by itself, so where it is follows from the time alone.
 */
record Speck(double birth, double life, double x, double y, double vx, double vy, double fall, int color, int width, int height,
		boolean spark) {
	/** Draws it as it is at {@code t}, if it is there at all, {@code fade} times as strong. */
	void paint(Pixels on, double t, double fade) {
		double age = t - birth;
		double u = age / life;
		if (u < 0 || u >= 1) {
			return;
		}
		int shrink = spark && u >= .5 ? 1 : 0;
		on.alpha = fade * (spark ? 1 - u * u : (1 - u) * .85 * Math.min(1, u * 8));
		on.fill((int) Math.round(x + vx * age), (int) Math.round(y + vy * age + fall * age * age / 2), width - shrink, height - shrink, color);
		on.alpha = 1;
	}
}
