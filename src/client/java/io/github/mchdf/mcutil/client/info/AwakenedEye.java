package io.github.mchdf.mcutil.client.info;

import static io.github.mchdf.mcutil.client.info.Motion.hash;
import static io.github.mchdf.mcutil.client.info.Motion.out;
import static io.github.mchdf.mcutil.client.info.Motion.span;
import static io.github.mchdf.mcutil.client.info.Motion.spring;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** The red eye that opens on the card, looks left and right, blinks and shuts before an awakened run is named. */
final class AwakenedEye {
	private static final int HALF_WIDTH = 84;
	private static final double IRIS = 21.5;

	private AwakenedEye() {
	}

	/** Draws it around the origin as it is at {@code t} seconds; before .2 and after 1.1 it is shut and not there. */
	static void paint(Pixels on, double t) {
		double lid = t < .2 ? 0 : t < .5 ? spring(span(t, .2, .3), 1.2)
				: t < .98 ? 1 - .75 * (span(t, .72, .05) - span(t, .77, .06)) : 1 - span(t, .98, .13);
		if (lid <= 0) {
			return;
		}
		int look = (int) Math.round(t < .56 ? 0 : t < .72 ? -17 * out(span(t, .56, .06)) : -17 + 34 * out(span(t, .8, .07)));
		for (int x = -HALF_WIDTH; x < HALF_WIDTH; x++) {
			int half = half(x, lid);
			if (half > 0) {
				on.fill(x, -half - 2, 1, half * 2 + 4, Colors.INK);
				for (int y = -half; y < half; y++) {
					on.dot(x, y, white(x, y));
				}
				on.dot(x, -half - 1, 0xFFFF5A52);
				on.dot(x, half, 0xFFA81F2A);
			}
		}
		for (int y = -21; y <= 21; y++) {
			int r = (int) Math.round(Math.sqrt(IRIS * IRIS - y * y));
			for (int x = -r; x < r; x++) {
				int half = half(x + look, lid);
				if (y >= -half && y < half) {
					on.dot(x + look, y, iris(x, y));
				}
			}
		}
		if (lid > .7) {
			on.fill(look - 11, -12, 4, 4, 0xFFFFF6DC);
		}
	}

	/** How far the lids are open at this column, up and down each. */
	private static int half(int x, double lid) {
		double side = (x + .5) / HALF_WIDTH;
		return (int) Math.round(lid * 25 * Math.pow(Math.max(0, 1 - side * side), .75));
	}

	/** The white of the eye, which is dark red with veins. */
	private static int white(int x, int y) {
		int far = Math.abs(x);
		boolean vein = far > 30 && far < 66 && Math.abs(y - Integer.signum(x) * Math.round(Math.sin(x * .23) * 3 + (far - 60) * .12)) < 1
				|| far > 32 && far < 52 && Math.abs(y + 9 + Math.round(Math.sin(x * .31) * 2)) < 1;
		double d = Math.pow(x / 84.0, 2) + Math.pow(y / 27.0, 2) + (hash(x * 7 + y * 31) - .5) * .12;
		return vein ? 0xFFC2303A : d < .22 ? 0xFFA02A33 : d < .5 ? 0xFF7E1B25 : d < .78 ? 0xFF5E121C : 0xFF430D15;
	}

	private static int iris(int x, int y) {
		double d = Math.hypot(x + .5, y) / IRIS;
		boolean slit = Math.abs(x + .5) < 4.2 * Math.sqrt(Math.max(0, 1 - y * y / 324.0));
		return slit ? Colors.INK : d > .9 ? 0xFF8E1A20 : d > .62 ? 0xFFE8432F : d > .36 ? 0xFFFF8A3C : Colors.GOLD;
	}
}
