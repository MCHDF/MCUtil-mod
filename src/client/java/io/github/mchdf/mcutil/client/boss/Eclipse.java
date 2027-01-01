package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Dots.grain;
import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.QueenBar.HEAD_X;
import static io.github.mchdf.mcutil.client.boss.QueenBar.HEAD_Y;
import static io.github.mchdf.mcutil.client.boss.QueenBar.RING;
import static io.github.mchdf.mcutil.client.boss.QueenBar.TAU;
import static io.github.mchdf.mcutil.client.boss.QueenBar.ease;
import static io.github.mchdf.mcutil.client.boss.QueenBar.wrap;
import static io.github.mchdf.mcutil.client.boss.Sheet.HEIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MARGIN;
import static io.github.mchdf.mcutil.client.boss.Sheet.WIDTH;

/**
 * Paints the bar of the Queen of the Void: her {@link QueenNight night}, her {@link QueenDay day}, and how the one becomes the
 * other. All times are in milliseconds since she awoke, or since she died.
 *
 * <p>The awakening: the light goes out from the far end to her eye, one bead of it swells on the thin ring that is left, the
 * eye tears open, and a front of new colours runs out from it. When she dies they come back the same way.
 */
final class Eclipse implements Look.Brush {
	/** The ten colours of the night, and after them those of the day: the same numbers turned inside out, from white to ink. */
	static final int[] COLORS = {0x050412, 0x0D1217, 0x0B212A, 0x062E37, 0x034150, 0x074857, 0x05625D, 0x009295, 0x29DFEB, 0xE2FFFB,
			0xF4FFFD, 0xE3F6F4, 0xC9E6E6, 0xB2D8DB, 0x96C4CB, 0x7FB4BE, 0x5A97A6, 0x2B6E80, 0x0B2F3C, 0x020A12};
	/** The first of them that belongs to the day. */
	static final int DAY = 10;

	/** The light has gone out; the bead begins to swell; the eye tears open; the front has come to the end of the bar, so far from her eye. */
	static final double DARK = 640;
	private static final double BEAD = 720;
	static final double TEAR = 1380;
	static final double RUN = 2200;
	private static final double FAR = 272;
	/** The way back begins and ends. */
	private static final double BACK = 300;
	static final double HOME = 1120;

	/** What the colours of the night become when the light has gone out. */
	private static final int[] OUT = {0, 0, 0, 1, 1, 1, 1, 2, 3, 3};
	/** How far each pixel is from her eye. */
	private static final float[] DISTANCE = new float[WIDTH * HEIGHT];
	/** How long the streak is that the front trails behind it there: in ninety directions near her, further out in rows. */
	private static final float[] STREAK = new float[WIDTH * HEIGHT];

	static {
		for (int i = 0; i < DISTANCE.length; i++) {
			int x = i % WIDTH - MARGIN - HEAD_X;
			int y = i / WIDTH - HEAD_Y;
			DISTANCE[i] = (float) Math.hypot(x, y);
			STREAK[i] = (float) (Math.hypot(x, y) < 44 ? rnd(floor(wrap(Math.atan2(x, -y) / TAU, 1) * 90), 71) : rnd(y, 72));
		}
	}

	private final Sheet on;
	private final QueenNight night = new QueenNight();
	private final QueenDay day = new QueenDay();

	Eclipse(Sheet on) {
		this.on = on;
	}

	/** When the front comes to what is so far from her eye. */
	static double passed(double distance) {
		return TEAR + (RUN - TEAR) * Math.pow(distance / FAR, 1 / 1.15);
	}

	/** How far from her eye the front is on its way back. */
	static double back(double dead) {
		return dead < BACK ? FAR + 40 : FAR * (1 - Math.pow(Math.clamp((dead - BACK) / (HOME - BACK), 0, 1), 1.25));
	}

	@Override
	public void paint(double t, Moment s) {
		boolean dying = s.dead >= 0;
		double front = s.woke >= RUN ? FAR + 40 : s.woke < TEAR ? 0 : FAR * Math.pow((s.woke - TEAR) / (RUN - TEAR), 1.15);
		if (dying) {
			front = Math.min(front, back(s.dead));
		}
		if (!s.awake || s.gone > 0) {
			front = 0;
		}
		if (front > 0) {
			day.paint(t, s);
		}
		if (front < FAR + 30) {
			night.paint(t, s);
			if (s.awake && !dying) {
				goOut(s.woke);
			}
		}
		for (int i = 0; i < on.argb.length; i++) {
			int color = front > DISTANCE[i] ? day(i, front, dying) : night.on.px[i];
			on.argb[i] = color < 0 ? 0 : 0xFF000000 | COLORS[color];
		}
	}

	/** A pixel that the front has passed, hot at its edge. */
	private int day(int i, double front, boolean home) {
		int color = day.on.px[i];
		double since = front - DISTANCE[i];
		int x = i % WIDTH - MARGIN;
		int y = i / WIDTH;
		// Near her eye it is a circle, further out only as high as the bar.
		double high = front < 40 ? 60 : Math.max(18, 60 - (front - 40) * 1.1);
		double off = Math.abs(y - HEAD_Y);
		if (front < FAR + 30 && off <= high) {
			double thin = front > 60 ? (off - high + 5) / 5 : 0;
			if (home) {
				if (since < 1.6 - thin) {
					color = 9;
				} else if (color >= 0 && since < 5) {
					color = Math.min(9, color + 1);
				}
			} else if (since < 2.2 - thin) {
				color = thin > .5 ? 8 : 9;
			} else if (since < 3.6 - thin * 2) {
				color = 8;
			} else if (since < 22 && color >= 0) {
				if (DISTANCE[i] > RING && grain(x, y) < 1.2 - since / 20) {
					color = Math.min(9, Math.max(3, color + (since < 9 ? 2 : 1)));
				}
			} else if (since < Math.min(22, 4 + Math.pow(STREAK[i], 3) * 18) && STREAK[i] > .55 && off < high - 2) {
				color = since < 7 ? 8 : since < 12 ? 7 : 6;
			}
		}
		return color < 0 ? color : color + DAY;
	}

	/** A slit of light runs to her eye and leaves darkness behind. */
	private void goOut(double woke) {
		Dots on = night.on;
		double slit = 288 - 316 * Math.pow(woke / DARK, 1.2);
		for (int i = 0; i < on.px.length; i++) {
			int color = on.px[i];
			double past = i % WIDTH - MARGIN - slit;
			if (color < 0 || past <= -14) {
				continue;
			}
			if (past > 1) {
				on.px[i] = (byte) OUT[color];
			} else if (past > -1) {
				on.px[i] = 9;
			} else if (color > 2 && grain(i % WIDTH - MARGIN, i / WIDTH) < 1 + past / 14) {
				on.px[i] = (byte) Math.min(9, color + 2);
			}
		}
		for (int k = 0; slit > HEAD_X && k < 26; k++) {
			on.dot(slit + k, HEAD_Y - 1, k < 6 ? 9 : k < 14 ? 8 : 7, 1 - k / 30.0);
		}
		bead(woke);
	}

	/**
	 * Only a hair of light is left round the black sun. One bead of it swells to a cut diamond, and from there the ring takes on
	 * the new colours.
	 */
	private void bead(double woke) {
		Dots on = night.on;
		double grown = Math.clamp((woke - BEAD) / (TEAR - BEAD), 0, 1);
		double shown = (woke - DARK * .82) / 120;
		if (shown <= 0) {
			return;
		}
		for (QueenBar.Spot spot : QueenBar.CIRCLE) {
			double far = 2 * Math.min(wrap(spot.turn() - .125, 1), wrap(.125 - spot.turn(), 1));
			on.dot(HEAD_X + spot.x(), HEAD_Y + spot.y(), far < grown * 1.15 ? DAY + (far < grown * .6 ? 9 : 8) : shown < 1 ? 7 : 8);
		}
		if (woke < BEAD) {
			return;
		}
		int x = round(HEAD_X + RING * Math.sin(TAU / 8));
		int y = round(HEAD_Y - RING * Math.cos(TAU / 8));
		int size = floor(ease(grown) * 5.99);
		int reach = round(3 + ease(grown) * 20 + (woke > TEAR - 90 ? 8 : 0));
		for (int k = size; k <= reach; k++) {
			double a = (k - size) / (reach - size + 1.0);
			int color = a < .3 ? 9 : a < .6 ? 8 : a < .82 ? 7 : 6;
			on.dot(x + k, y, DAY + color);
			on.dot(x - k, y, DAY + color);
			on.dot(x, y + k, DAY + color);
			on.dot(x, y - k, DAY + color);
			for (int turn = 0; k < size + reach * .3 && turn < 4; turn++) {
				on.dot(x + (turn % 2 == 0 ? k : -k) * .8, y + (turn < 2 ? k : -k) * .8, DAY + (color > 8 ? 8 : 7));
			}
		}
		for (int j = -size - 1; j <= size + 1; j++) {
			for (int i = -size - 1; i <= size + 1; i++) {
				int far = Math.abs(i) + Math.abs(j);
				if (far <= size + 1) {
					boolean facet = size > 3 && (far == 2 || far > 2 && (i == 0 || j == 0));
					on.dot(x + i, y + j, DAY + (far > size ? 0 : far == size || facet ? 8 : size > 3 && i + j > 1 ? 7 : 9));
				}
			}
		}
	}
}
