package io.github.mchdf.mcutil.client.gear;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** The place in the middle of the window where the character stands: light, a circle on the floor and candles around it. */
final class GearScene {
	/** What {@link #floor} covers. */
	static final Area FLOOR = new Area(140, 40, 200, 187);
	/** What {@link #flames} covers. */
	static final Area FLAMES = new Area(170, 172, 144, 44);

	private static final int CX = 240;
	private static final int CY = 207;
	private static final int RX = 66;
	private static final int RY = 13;
	private static final int CIRCLE = 0xFFE03A44;
	private static final int MARKS = 0xFFFF8A86;
	private static final int GLOW_NEAR = 0x6B962034;
	private static final int GLOW_FAR = 0x296E2878;
	private static final int SHADOW = 0xCC080306;
	private static final int FLAME = 0xFFF29A2E;
	private static final int WAX_SHADE = 0xFFA8957F;
	private static final int EMBER = 0xFFFF9C6A;
	/** Where each candle stands and how high it is. */
	private static final int[][] CANDLES = {{176, 206, 7}, {304, 206, 7}, {196, 195, 5}, {284, 195, 6}};
	/** Where each ember starts and how far into its way it is at the beginning, in milliseconds. */
	private static final int[][] EMBERS = {{190, 200, 0}, {214, 212, 900}, {262, 214, 1700}, {286, 201, 500}, {228, 204, 2300}, {252, 199, 2800},
			{204, 209, 3300}, {276, 208, 1300}};
	private static final double EMBER_WAY = 3.8;
	private static final double EMBER_HEIGHT = 70 / 3.0;

	private GearScene() {
	}

	/** How bright the floor is: it breathes once every four seconds. */
	static double breath(double t) {
		return .875 - .125 * Math.cos(t * Math.PI / 2);
	}

	/** The light behind the character and the circle under it. Neither moves; both fade with {@link #breath}. */
	static void floor(Pixels on) {
		on.translate(-FLOOR.x(), -FLOOR.y());
		for (int y = FLOOR.y(); y < FLOOR.y() + FLOOR.h(); y++) {
			for (int x = FLOOR.x(); x < FLOOR.x() + FLOOR.w(); x++) {
				double far = Math.hypot((x + .5 - CX) / 100, (y + .5 - 133.3) / 93.3);
				if (far < 1) {
					on.dot(x, y, far < .6 ? Colors.mix(GLOW_NEAR, GLOW_FAR, far / .6) : Colors.alpha(GLOW_FAR, (1 - far) / .4));
				}
			}
		}
		for (int i = 0; i < 720; i++) {
			onRing(on, i * Math.PI / 360, 1, CIRCLE);
			onRing(on, i * Math.PI / 360, .72, CIRCLE);
		}
		for (int i = 0; i < 6; i++) {
			star(on, i * Math.PI / 3 + Math.PI / 6);
		}
		for (int i = 0; i < 24; i++) {
			for (double r : i % 2 == 0 ? new double[] {.8, .86, .92} : new double[] {.86}) {
				onRing(on, i * Math.PI / 12, r, MARKS);
			}
		}
	}

	private static void onRing(Pixels on, double angle, double r, int color) {
		on.dot((int) Math.round(CX + RX * r * Math.cos(angle)), (int) Math.round(CY + RY * r * Math.sin(angle)), color);
	}

	/** One line of the star inside the circle, from this angle to the next but one of its six points. */
	private static void star(Pixels on, double angle) {
		double to = angle + Math.PI * 2 / 3;
		for (int i = 0; i <= 80; i++) {
			double x = Math.cos(angle) + (Math.cos(to) - Math.cos(angle)) * i / 80;
			double y = Math.sin(angle) + (Math.sin(to) - Math.sin(angle)) * i / 80;
			on.dot((int) Math.round(CX + RX * .72 * x), (int) Math.round(CY + RY * .72 * y), CIRCLE);
		}
	}

	/** Candles, embers and the character's shadow, {@code t} seconds in. */
	static void flames(Pixels on, double t) {
		on.translate(-FLAMES.x(), -FLAMES.y());
		for (int i = 0; i < CANDLES.length; i++) {
			int x = CANDLES[i][0];
			int top = CANDLES[i][1] - CANDLES[i][2];
			on.fill(x, top, 3, CANDLES[i][2], Colors.BONE);
			on.fill(x + 2, top, 1, CANDLES[i][2], WAX_SHADE);
			if ((t + i * .23) % .7 < .35) {
				on.fill(x + 1, top - 4, 1, 3, Colors.GOLD);
				on.fill(x, top - 2, 3, 1, Colors.GOLD);
			} else {
				on.fill(x + 1, top - 3, 1, 2, FLAME);
				on.fill(x + 1, top - 2, 2, 1, FLAME);
			}
		}
		for (int[] ember : EMBERS) {
			double way = (t + ember[2] / 1000.0) % EMBER_WAY / EMBER_WAY;
			double bright = way < .1 ? way * 9 : way < .7 ? .9 - (way - .1) * 2 / 3 : (1 - way) * 5 / 3;
			on.dot(ember[0], (int) Math.round(ember[1] - way * EMBER_HEIGHT), Colors.alpha(EMBER, bright));
		}
		on.glow(CX, 206, 36, 8, SHADOW, 1);
	}
}
