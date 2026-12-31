package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Dots.grain;
import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.DEPTH;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MARGIN;
import static io.github.mchdf.mcutil.client.boss.Sheet.MIDDLE;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.SPAN;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Sheet.WIDTH;

/**
 * Her bar once she is awake: tracery in place of the ruler, star trails for health, small eyes where the phases ended, and
 * eight blades around her own eye, which is torn open.
 */
final class QueenDay extends QueenBar {
	/** Where the arches of the tracery stand, two to an hour, eight or nine pixels wide: from the top down, whose last row lies on the trough. */
	private static final int[] ARCHES = new int[25];
	private static final String[] NARROW = {"...oo...", "..#..#..", ".#....#.", "#..++..#"};
	private static final String[] BROAD = {"....o....", "...#.#...", ".##...##.", "#...+...#"};
	/** The tracks of the star trails: how bright, how long, how far to the next, how fast in pixels a second, and where they start. */
	private static final double[][] TRACKS = new double[20][];
	private static final int[] BRIGHT = {8, 6, 7, 5, 8, 6, 7};
	/** How far the health reaches past its front, row by row. */
	private static final int[] TIP = {-3, -1, 0, 1, 1, 1, 1, 0, -1, -3};
	/** Faint stars where there is no health: where, and in which row. */
	private static final double[][] STARS = new double[22][];
	private static final String SMALL = "012322222111000";
	/**
	 * The eight blades, like the star of a compass, clockwise from the top: four great ones and four small ones between them. The
	 * one above is the longest, her crown; the right one is short and runs into the bar. Each number says how far a blade reaches
	 * to either side of its ridge, step by step from the point near the eye: out to a hard shoulder, then in along two hollow
	 * edges to a needle.
	 */
	private static final String[] BLADES = {"0123433222111000", SMALL, "0123221000", SMALL, "0123433221100", SMALL, "01234332211000", SMALL};

	static {
		for (int i = 0; i < ARCHES.length; i++) {
			ARCHES[i] = LEFT + round(i * SPAN / 24.0);
		}
		ARCHES[24]--;
		for (int i = 0; i < TRACKS.length; i++) {
			TRACKS[i] = new double[] {BRIGHT[i % 7], 24 + rnd(i, 21) * 34, 5 + rnd(i, 22) * 9, 12 + rnd(i, 23) * 15, rnd(i, 24) * 90};
		}
		for (int i = 0; i < STARS.length; i++) {
			STARS[i] = new double[] {rnd(i, 31) * SPAN, floor(rnd(i, 32) * 9)};
		}
	}

	void paint(double t, Moment s) {
		begin(t, s);
		lace();
		night();
		for (int hour = 3; hour < 12; hour += 3) {
			swell(HOURS[hour], grown(HOURS[hour]));
		}
		on.outline(0);
		on.outline(s.flash ? 9 : 8);
		for (int hour = 3; hour < 12; hour += 3) {
			watcher(HOURS[hour], grown(HOURS[hour]));
		}
		for (int hour = 1; hour < 12; hour++) {
			int x = HOURS[hour];
			if (hour % 3 != 0) {
				point(x, true, grown(x) * (x < LEFT + 72 ? .7 : 1));
			}
			point(x, false, grown(x));
		}
		double since = Math.max(0, s.woke - Eclipse.RUN + 120);
		hand(Math.max(Math.max(s.jolt() * 3, grown(RIGHT)), since < 1300 ? 4 * Sparks.bell(since / 1300) : 0), grown(RIGHT) > 0);
		needle();
		if (come < 1) {
			unfold();
		} else {
			petals();
			needle();
			air();
		}
		if (s.stagger >= 0 && come > .8) {
			gauge(s.stagger, 2);
		}
		head();
	}

	/** How far something has grown that the front of colour set going when it came to this place on the bar. */
	private double grown(int x) {
		return ease((s.woke - Eclipse.passed(x - HEAD_X)) / 300);
	}

	// ---- the bar ----

	private void lace() {
		for (int x = START; x < LEFT - 1; x++) {
			for (int y = 0; y < DEPTH; y++) {
				on.dot(x, TOP + y, x == LEFT - 2 ? 8 : x == LEFT - 4 ? 5 : 1);
			}
		}
		for (int x = START; x < RIGHT + 3; x++) {
			frame(x, 0, x < front ? 8 : 5);
			for (int row = 1; row < FRAME; row++) {
				frame(x, row, x < front ? 2 : 1);
			}
		}
		for (int i = 0; i < ARCHES.length - 1; i++) {
			int left = ARCHES[i];
			boolean lit = left < front;
			String[] arch = ARCHES[i + 1] - left > 8 ? BROAD : NARROW;
			for (int row = 0; row < arch.length; row++) {
				for (int k = 0; k < arch[row].length(); k++) {
					switch (arch[row].charAt(k)) {
						case '#' -> frame(left + k, 4 - row, lit ? 8 : 4);
						case 'o' -> frame(left + k, 4 - row, lit ? 9 : 5);
						case '+' -> frame(left + k, 4 - row, lit ? 7 : 6);
						default -> {
						}
					}
				}
			}
		}
	}

	/** Star trails are long shallow arcs round one far point, each with its own pace. */
	private static int trail(int x, int y, double t) {
		double arc = y + 5 + (x - SPAN / 2) * (x - SPAN / 2) / 2300.0;
		int k = floor(arc);
		double[] track = TRACKS[arc - k < rnd(k, 25) * .95 ? k - 1 : k];
		int bright = (int) track[0];
		double length = track[1];
		double at = wrap(x + track[4] - t * track[3] / 1000, length + track[2]);
		return at > length ? 3 : at > length - 3 ? Math.min(9, bright + 1)
				: at < length * .3 ? Math.max(4, bright - 1 - (at < length * .12 ? 1 : 0)) : bright;
	}

	/** The trough: her health in star trails, and beyond it faint clouds. */
	private void night() {
		double wide = front - LEFT;
		on.box(LEFT - 1, TOP, SPAN + 2, DEPTH, 0);
		for (int y = 0; y < DEPTH; y++) {
			for (int x = 0; x < SPAN; x++) {
				double left = wide + TIP[y] - x;
				if (left > 0 && wide > 0) {
					int color = trail(x, y, t);
					if (left < 16 && grain(x, y) < 1 - left / 16) {
						color = Math.min(9, color + 1);
					}
					on.dot(LEFT + x, TOP + y, left < 3 ? 9 : left < 6 ? Math.max(8, color) : color);
				} else {
					double cloud = cloud(x * .8, y, t * .6);
					on.dot(LEFT + x, TOP + y, cloud > .3 && trail(x, y, t * .4) > 6 || cloud + (grain(x, y) - .5) * .12 > .5 ? 2 : cloud > .3 ? 1 : 0);
				}
			}
		}
		for (int i = 0; i < STARS.length; i++) {
			double blink = Math.sin(t / (700 + i * 40) + i * 2.4);
			if (STARS[i][0] > wide + 6 && blink > -.4) {
				on.dot(LEFT + STARS[i][0], TOP + STARS[i][1], blink > .6 ? 6 : 4);
			}
		}
	}

	/** The frame swells where a small eye will open. */
	private void swell(int x, double k) {
		for (int i = -8; i <= 8; i++) {
			for (int j = 0; j < round(3.3 * k * (1 - i / 8.5 * (i / 8.5))); j++) {
				on.dot(x + i, TOP - FRAME - 1 - j, 1);
			}
		}
	}

	/** A small almond eye set into the frame where a phase ended. It looks at the end of her health. */
	private void watcher(int x, double k) {
		boolean lit = x < front;
		int look = Math.clamp(round((front - x) / 30), -2, 2);
		int y = TOP - FRAME - 1;
		for (int i = -8; i <= 8; i++) {
			int half = round(4 * k * (1 - i / 8.6 * (i / 8.6)));
			for (int j = 1 - half; j < half; j++) {
				on.dot(x + i, y + j, j == 1 - half ? 0 : Math.abs(i - look) < 5 ? lit ? 5 : 4 : 3);
			}
			on.dot(x + i, y + half, lit ? 8 : 6);
		}
		for (int j = -2; k > .6 && j <= 2; j++) {
			for (int i = -2; i <= 2; i++) {
				if (Math.abs(i) + Math.abs(j) < 4) {
					boolean rim = Math.abs(i) == 2 || Math.abs(j) == 2;
					on.dot(x + look + i, y + j, rim ? lit ? 9 : 7 : i != 0 || j != 0 ? 0 : lit ? 9 : 8);
				}
			}
		}
	}

	/** A point of light at every other hour, with a ray outwards. */
	private void point(int x, boolean above, double k) {
		int dim = x < front ? 0 : 2;
		int y = above ? TOP - FRAME - 2 : BOTTOM + FRAME + 1;
		on.cross(x, y, 8 - dim);
		on.dot(x, y, 9 - dim);
		for (int j = 1; j <= round(k * 3); j++) {
			on.dot(x, above ? y - j - 1 : y + j + 1, 9 - dim - j);
		}
	}

	/** Her health ends at a hand of light that stands right across the bar and a little beyond. */
	private void needle() {
		if (s.hp <= 0 || s.hp >= SPAN) {
			return;
		}
		int x = round(front);
		int top = TOP - FRAME - 5;
		int bottom = BOTTOM + FRAME + 4;
		for (int y = top; y <= bottom; y++) {
			if (y < TOP || y >= BOTTOM) {
				int side = y == top + 1 || y == bottom - 1 ? 8 : 0;
				on.dot(x - 1, y, side);
				on.dot(x + 1, y, side);
			}
			on.dot(x, y, 9);
		}
	}

	/** Sparks of the needle, and dust that rises from the health on both sides. */
	private void air() {
		if (s.hp <= 0) {
			return;
		}
		Sparks.spray(s.enraged ? 22 : 12, s.now, 1050, (i, age, u, v) -> {
			double turn = (v - .5) * 2.5;
			double r = 2 + (1 - Math.pow(1 - age, 1.7)) * (10 + u * 24);
			double x = front + 1 + Math.cos(turn) * r;
			double y = MIDDLE - .5 + (u - .5) * 6 + Math.sin(turn) * r * .9;
			int color = age < .25 ? 9 : age < .5 ? 8 : age < .75 ? 7 : 6;
			on.dot(x, y, color);
			if (i % 4 == 0 && age < .6) {
				on.cross(x, y, color - 1);
			}
		});
		Sparks.spray(6, s.now, 1900, (i, age, u, v) -> on.dot(LEFT + u * s.hp + Math.sin(age * 5 + i) * 2,
				i % 3 != 0 ? TOP - FRAME - 4 - age * 9 : BOTTOM + FRAME + 3 + age * 9, age < .4 ? 8 : age < .7 ? 7 : 5));
	}

	/** Lost health flares up whole and falls apart in petals that drift off. */
	private void petals() {
		for (Moment.Hit lost : s.hits) {
			double wide = lost.to() - lost.from();
			double age = s.now - lost.at();
			if (age < 110 && wide > 1.5) {
				on.box(LEFT + lost.from(), TOP, Math.max(3, wide), DEPTH, age < 55 ? 9 : 8);
			}
			loose.clear();
			int count = Math.clamp(round(wide * .7) + 1, 1, 16);
			for (int i = 0; i < count; i++) {
				double a = (age - 50 - rnd(i, lost.seed()) * 150) / (1150 + rnd(i, lost.seed() + 1) * 380);
				if (a <= 0 || a >= 1) {
					continue;
				}
				double out = 1 - (1 - a) * (1 - a);
				int way = i % 2 != 0 ? 1 : -1;
				double x = LEFT + lost.from() + (i + rnd(i, lost.seed() + 2)) / count * Math.max(3, wide) + out * (14 + rnd(i, lost.seed() + 3) * 40);
				double y = MIDDLE - .5 + way * (1.5 + out * (5 + rnd(i, lost.seed() + 5) * 15)) + Math.sin(a * 7 + i * 2) * 1.6;
				// It turns in sixteen steps, or its few pixels would flicker.
				double turn = round((rnd(i, lost.seed() + 6) + a * way * .8) * 16) / 16.0 * TAU;
				petal(round(x), round(y), turn, 4.4 - a * 1.5, 2.1 - a * .8, a < .14 ? 9 : a < .5 ? 8 : a < .74 ? 7 : 6);
			}
			on.lay(loose);
		}
	}

	private void petal(int x, int y, double turn, double length, double half, int color) {
		double cos = Math.cos(turn);
		double sin = Math.sin(turn);
		int reach = (int) Math.ceil(length);
		for (int j = -reach; j <= reach; j++) {
			for (int i = -reach; i <= reach; i++) {
				double a = (i * cos + j * sin) / length;
				double b = j * cos - i * sin;
				if (Math.abs(a) <= 1 && Math.abs(b) <= Math.max(.5, half * Math.sqrt(1 - a * a) * (1 - a * .45))) {
					loose.dot(x + i, y + j, a < -.72 ? Math.min(9, color + 1) : b > .4 ? Math.max(4, color - 2) : color);
				}
			}
		}
	}

	// ---- her head ----

	private void head() {
		double torn = s.woke - Eclipse.TEAR;
		int cx = headX(s.hit);
		int cy = headY(come < 1 || s.dead >= 0 || s.woke < Eclipse.RUN);
		// The last blade is out when the front of colour comes to the end of the bar. When she dies they go back before it is home.
		double out = Math.clamp((torn - 150) / (Eclipse.RUN - Eclipse.TEAR - 150), 0, 1);
		double left = 1 - Math.clamp(s.dead / 900, 0, 1);
		blades(cx, cy, Math.min(Math.min(out, left), Math.clamp((come - .1) / .6, 0, 1)));
		// The disc, and a moat round it that no blade crosses.
		for (int y = -RING - 2; y <= RING + 2; y++) {
			for (int x = -RING - 2; x <= RING + 2; x++) {
				int r = round(Math.hypot(x, y));
				if (r < RING + 2 || r == RING + 2 && on.get(cx + x, cy + y) < 0) {
					on.dot(cx + x, cy + y, 0);
				}
			}
		}
		for (Spot spot : CIRCLE) {
			on.dot(cx + spot.x(), cy + spot.y(), 9);
		}
		// It sets out soon after her eye has torn open, and goes soon after her death.
		if (torn / 760 > .3087 && left > .715 && come > .5825 && !s.groggy) {
			bead(cx, cy);
		}
		// The eye tears open a little too far at first.
		double open = s.woke < Eclipse.RUN + 400 ? Math.clamp(torn / 130, 0, 1) * (1 + .22 * Sparks.bell(torn / 700)) : 1;
		double lid = (s.hit < 340 ? 1.24 - .2 * (s.hit / 340) : s.groggy ? .5 + .12 * Math.sin(s.now / 230)
				: (1 - (s.woke > Eclipse.RUN + 900 ? blink() : 0)) * (s.enraged ? .84 : 1.04)) * open * (come < 1 ? ease((come - .6) / .3) : 1);
		if (lid > .12) {
			gaze(cx, cy, lid);
		} else {
			for (int x = -11; x <= 11; x++) {
				on.dot(cx + x, cy + round(-x * TILT), 9);
			}
		}
	}

	/**
	 * They come out from behind the disc one after the other, clockwise from the top: each shoots out a little too far and then
	 * stands still.
	 */
	private void blades(int cx, int cy, double drawn) {
		loose.clear();
		int push = round(s.jolt() * 2 + (s.enraged ? Math.sin(s.now / 90) * .7 : 0));
		for (int i = 0; i < BLADES.length; i++) {
			boolean small = i % 2 != 0;
			double u = Math.clamp((drawn * 10 - i) / 3, 0, 1) - 1;
			if (u <= -1) {
				continue;
			}
			double way = (BLADES[i].length() + 3) / (small ? 2.0 : 1) * (2.7 * u * u * u + 1.7 * u * u);
			// A blow makes them all jump, the crown less, for there is no room above it. While she reels the great ones hang loose.
			int jump = small || i == 0 ? Math.ceilDiv(push, 2) : push;
			double sag = s.groggy && !small ? Math.sin(s.now / 260 + i * 1.3) - 1 : 0;
			// Now and then a glint runs along the next of them.
			int glint = floor(t / 1300) % 8 == i ? floor(t % 1300 / 30) : -9;
			blade(cx, cy, i, (small ? 12 : 16) + round(way + jump + sag), glint);
		}
		// The bar passes in front of them, all but the plate that holds her head.
		byte[] bar = on.px.clone();
		on.lay(loose);
		for (int i = 0; i < bar.length; i++) {
			int x = i % WIDTH - MARGIN;
			int y = i / WIDTH;
			boolean plate = x >= START && x < LEFT - 2 && y >= TOP && y < BOTTOM;
			if (bar[i] >= 0 && !plate) {
				on.px[i] = bar[i];
			}
		}
	}

	/**
	 * Drawn upwards, or up and to the right, and turned by quarters for the rest. One half of a blade lies in the light and the
	 * other is dark; the ridge between them is hottest in the needle.
	 */
	private void blade(int cx, int cy, int i, int from, int glint) {
		int slant = i % 2;
		for (int k = 0; k < BLADES[i].length(); k++) {
			int half = BLADES[i].charAt(k) - '0';
			boolean fine = slant > 0 || k > 4 && half < 2;
			for (int d = -half; d <= half; d++) {
				if (slant > 0 && (d + k) % 2 != 0) {
					continue;
				}
				int x = slant > 0 ? from + (k + d) / 2 : d;
				int y = slant > 0 ? (d - k) / 2 - from : -from - k;
				for (int turn = i / 2; turn > 0; turn--) {
					int old = x;
					x = -y;
					y = old;
				}
				loose.dot(cx + x, cy + y, k >= glint && k <= glint + slant && d < 2 - half ? 9 : d == 0 ? fine ? 9 : 8
						: d < 0 ? slant > 0 || d == -half ? 8 : 6 : d < half ? 1 : fine ? 6 : 8);
			}
		}
	}

	/** The bead of light that woke her goes on round the ring, a step at a time, like the hand of a clock. */
	private void bead(int cx, int cy) {
		double turn = (.125 + floor(t / 420) / 72.0) * TAU;
		int x = round(cx + Math.sin(turn) * (RING + .4));
		int y = round(cy - Math.cos(turn) * (RING + .4));
		for (int j = -2; j <= 2; j++) {
			for (int i = -2; i <= 2; i++) {
				int far = Math.abs(i) + Math.abs(j);
				if (far < 4) {
					on.dot(x + i, y + j, far > 2 ? 0 : far == 2 && i != 0 && j != 0 ? 8 : 9);
				}
			}
		}
	}

	/** Her eye, torn open: the iris is a small rose window, with a cut diamond of light for a pupil. */
	private void gaze(int cx, int cy, double lid) {
		Lids lids = new Lids(lid * 6.9, lid * 5.6);
		double look = look(s.hit);
		int ix = round(look);
		int iy = round(-look * TILT - .3);
		int wide = s.hit < 340 ? 4 : 5;
		eye(cx, cy, lids, lid > .6, 6, (x, y, shade) -> {
			double far = Math.hypot(x - ix, y - iy);
			int r = round(far);
			return r == wide ? 8 : r == wide - 1 ? 6 : r == wide - 2 ? 7 : r < wide ? 0 : shade ? 3 : far < wide + 2.2 ? 6 : far < wide + 4 ? 5 : 4;
		});
		for (int y = -2; y <= 2; y++) {
			for (int x = -1; x <= 1; x++) {
				if (Math.abs(x) + Math.abs(y) < 2 + (x == 0 ? 1 : 0) && lids.show(ix + x, iy + y)) {
					on.dot(cx + ix + x, cy + iy + y, Math.abs(y) == 2 ? 8 : 9);
				}
			}
		}
	}
}
