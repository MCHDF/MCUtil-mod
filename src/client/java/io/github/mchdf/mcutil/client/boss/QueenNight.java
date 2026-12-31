package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Dots.grain;
import static io.github.mchdf.mcutil.client.boss.Moment.LONG_AGO;
import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.DEPTH;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MIDDLE;
import static io.github.mchdf.mcutil.client.boss.Sheet.REACH;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.SPAN;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;

/**
 * Her bar until she awakens: engraved dark glass, and behind it her health, which is space itself. After her death, when the
 * colours of the awakening have gone back into her eye, it is there once more, dim, and shuts for good.
 */
final class QueenNight extends QueenBar {
	/** How long the crystals of her crown are, one for every hour. */
	private static final double[] CROWN = {7, 9, 7.5, 10, 8, 12, 12, 8, 10, 7.5, 9, 7};
	/** Stars in her health: where, in which row, and how slowly they drift. */
	private static final double[][] STARS = new double[30][];
	/** What the colours become when the bar is dim. */
	private static final int[] DIM = {0, 0, 1, 2, 3, 4, 4, 5, 7, 8};

	static {
		for (int i = 0; i < STARS.length; i++) {
			STARS[i] = new double[] {rnd(i, 1) * SPAN, 1 + floor(rnd(i, 2) * 8), 90 + rnd(i, 3) * 260};
		}
	}

	/** Whether the awakened state has left her: she is dead. */
	private boolean dim;
	/** As in {@link Moment}, but what happened after her awakening is not to be seen here. */
	private double hit;
	private double broke;
	private double stagger;
	private double jolt;
	/** How far the ring round her head has broken into tongues of light. */
	private double torn;
	/** How far her eye has fallen shut for the awakening. */
	private double sleep;

	void paint(double t, Moment s) {
		begin(t, s);
		dim = s.awake && s.dead >= 0;
		hit = dim ? LONG_AGO : s.hit;
		jolt = dim ? 0 : s.jolt();
		broke = s.awake ? LONG_AGO : s.broke;
		stagger = s.awake && !dim ? s.before : s.stagger;
		sleep = s.awake && !dim ? ease((s.woke - 260) / 330) : 0;
		// In the last quarter of her health.
		torn = s.hp > SPAN * .2501 ? 0 : (s.phase == 4 ? ease(broke / 700) : 1) * (1 - sleep);
		glass();
		space();
		on.outline(0);
		on.outline(broke < 110 || hit < 70 || s.raged < 160 || s.enraged && floor(s.now / 240) % 2 != 0 ? 9 : 8);
		hand(Math.max(jolt * 3, Math.max(broke < 1300 ? 4 * Sparks.bell(broke / 1300) : 0, s.gone > 0 ? 2 : 0)), false);
		marks();
		strike();
		if (!dim) {
			slabs();
		}
		boolean gauge = stagger >= 0 && come > .8 && s.gone <= 0;
		if (dim) {
			if (gauge) {
				gauge(stagger, 0);
			}
			for (int i = 0; i < on.px.length; i++) {
				on.px[i] = on.px[i] < 0 ? on.px[i] : (byte) DIM[on.px[i]];
			}
		}
		if (come < 1) {
			unfold();
		}
		if (s.gone > 0) {
			shut();
		} else if (gauge && !dim) {
			gauge(stagger, 0);
		}
		if (come >= 1 && s.gone <= 0) {
			air();
		}
		if (s.gone < 1) {
			head();
		}
		dying();
		if (s.groggy) {
			stars();
		}
		if (!s.calm) {
			// The whole bar gives a small start when it is hit, and dips once when the boss reels.
			double hard = Math.min(1, .45 + (s.ghost - s.hp) / 60);
			on.shift(hit < 160 ? round(Math.sin(hit / 26) * 1.3 * hard * (1 - hit / 200)) : 0,
					s.stunned < 300 ? round(Math.sin(s.stunned / 300 * Math.PI) * 2) : 0);
		}
	}

	// ---- the bar ----

	/** How strongly the mark of this hour still rings when a new phase begins: they strike one after another. */
	private double ring(int hour) {
		double a = (broke - 60 - hour * 78) / 420;
		return a < 0 || a > 1 ? 0 : Math.pow(1 - a, 1.6);
	}

	/** The frame: a thin engraved line beside the trough, a ruler standing on it, and dark glass. */
	private void glass() {
		for (int x = START; x < RIGHT + 3; x++) {
			for (int row = 0; row < FRAME; row++) {
				on.dot(x, TOP - 1 - row, glass(x, row, x + row, 0));
				on.dot(x, BOTTOM + row, glass(x, row, x - row, 7));
			}
		}
		for (int hour = 0; hour < 12; hour++) {
			for (int k = 3; k < 16; k += 3) {
				int x = HOURS[hour] + k;
				frame(x, 1, x < front ? 6 : 3);
				if (k == 9) {
					frame(x, 2, x < front ? 5 : 3);
				}
			}
		}
		for (int hour = 0; hour < HOURS.length; hour++) {
			for (int row = 1; row < 4; row++) {
				frame(HOURS[hour], row, ring(hour) > .2 ? 9 : HOURS[hour] <= front ? 8 : 5);
			}
		}
		// The plate that holds her head, with the sign of the cube on it.
		for (int x = START; x < LEFT - 1; x++) {
			for (int y = 0; y < DEPTH; y++) {
				double far = Math.abs(x - 41) + Math.abs(y - 4.5);
				on.dot(x, TOP + y, x == LEFT - 2 || far < 1.6 ? 8 : far > 2.6 && far < 4 ? 7 : grain(x, y) < .3 ? 2 : 1);
			}
		}
		// The trough is a box that is empty but for the lines its lids once closed along.
		on.box(LEFT - 1, TOP, SPAN + 2, DEPTH, 0);
		for (int x = 0; x < SPAN; x++) {
			for (int y = 0; y < DEPTH; y++) {
				if (y == 5 || x % 10 == (y < 5 ? 0 : 5)) {
					on.dot(LEFT + x, TOP + y, 1);
				}
			}
		}
	}

	private int glass(int x, int row, int along, int seed) {
		boolean glint = wrap(along - t / 28, 190) < 7;
		return row == 0 ? x < front ? 7 : 4 : glint ? 3 : soft(x / 9.0, row / 2.0 + seed) > .56 ? 2 : 1;
	}

	private void space() {
		double wide = front - LEFT;
		if (wide <= 0) {
			return;
		}
		int flash = broke < 140 ? 3 : hit < 90 ? 2 : 0;
		for (int y = 0; y < DEPTH; y++) {
			double end = wide >= SPAN ? SPAN : Math.max(1, wide + (4.5 - y) * .34 + (y < 5 ? 5 : -5) * jolt);
			for (int x = 0; x < Math.min(SPAN, end); x++) {
				on.dot(LEFT + x, TOP + y, Math.min(9, space(x, y, end - x) + flash));
			}
			if (wide < SPAN || y > 0) {
				// Its front burns.
				int x = Math.min(RIGHT, LEFT + (int) Math.ceil(end)) - 1;
				boolean hot = y > 1 && y < 8;
				on.dot(x, TOP + y, hot ? 9 : 8);
				on.dot(x - 1, TOP + y, hot ? 9 : 8);
				on.dot(x - 2, TOP + y, 8, hot ? 1 : .5);
				on.dot(x - 3, TOP + y, 8, .4);
				if (x + 1 < RIGHT) {
					on.dot(x + 1, TOP + y, 7, .6);
				}
				if (x + 2 < RIGHT) {
					on.dot(x + 2, TOP + y, 5, .4);
				}
			}
		}
		for (int i = 0; i < STARS.length; i++) {
			double x = wrap(STARS[i][0] - t / STARS[i][2], SPAN);
			double y = TOP + STARS[i][1];
			double blink = Math.sin(t / (260 + i * 17) + i * 2.1);
			if (x > wide - 5) {
				continue;
			}
			if (i % 5 == 0 && blink > .2) {
				// Its rays do not leave the trough.
				on.dot(LEFT + Math.max(0, x - 1), y, 8);
				on.dot(LEFT + x + 1, y, 8);
				on.dot(LEFT + x, y - 1, 8);
				on.dot(LEFT + x, y + 1, 8);
			}
			on.dot(LEFT + x, y, blink > -.3 ? 9 : 8);
		}
	}

	/** Nebulae, brighter towards the front, and two bands of light that pass through them. */
	private int space(int x, int y, double left) {
		double grain = grain(x, y);
		double cloud = cloud(x, y, t);
		double band = wrap(x + y * 1.4 - t / 31, 96);
		int color = Math.clamp(floor(3.1 + (cloud - .27) * 9.8 + Math.max(0, 1 - left / 70) * 1.7 + grain), 3, cloud > .74 ? 8 : 7);
		if (band < 4 || band > 8 && band < 10) {
			color = Math.min(8, color + 1);
		}
		if (y == 0 && grain < .5) {
			color = Math.min(7, color + 1);
		}
		if (s.groggy && grain < .3 + .2 * Math.sin(s.now / 90)) {
			color = Math.min(9, color + 2);
		}
		if (s.enraged && Math.sin(s.now / 90 + x * .12) > .3) {
			color = Math.min(8, color + 1);
		}
		return color;
	}

	/**
	 * Where a phase ends a tooth reaches into the trough from above and below; once that phase is over only stubs are left. The
	 * last bound has none: nothing tells of the awakening.
	 */
	private void marks() {
		for (int i = 0; i < s.bounds.length - 1; i++) {
			int x = mark(i);
			for (int row = 0; row < 4; row++) {
				if (s.phase > i + 1) {
					frame(x, row, 5);
					frame(x, -1, 5);
					continue;
				}
				int half = row < 2 ? 1 : 0;
				for (int a = -half - 1; a <= half + 1; a++) {
					frame(x + a, -1 - row, Math.abs(a) > half ? 0 : a == 0 ? 9 : 7);
				}
			}
			if (s.phase <= i + 1) {
				for (int row = 0; row < FRAME + 3; row++) {
					if (row >= FRAME && row < FRAME + 2) {
						frame(x - 1, row, row == FRAME ? 8 : 0);
						frame(x + 1, row, row == FRAME ? 8 : 0);
					}
					frame(x, row, row < FRAME + 2 ? 9 : 8);
				}
			}
		}
	}

	private int mark(int bound) {
		return LEFT + round(s.bounds[bound] * SPAN);
	}

	/**
	 * A new phase: the hours strike one after another, and a line of light runs through the engraving, out along the top and back
	 * below. The mark of the phase that is over flies to pieces.
	 */
	private void strike() {
		if (broke < 1300) {
			for (int hour = 0; hour < HOURS.length; hour++) {
				int x = HOURS[hour];
				double high = (x < LEFT + 72 ? 7 : 12) * ring(hour);
				for (int k = 0; k < high; k++) {
					ray(x, TOP - FRAME - 2 - k, k / high);
					// The gauge has its place there.
					if (x > LEFT + 112 || x < LEFT + 20) {
						ray(x, BOTTOM + FRAME + 1 + k, k / high);
					}
				}
			}
			double at = broke / 1050 * (SPAN * 2 + 40);
			for (int k = 0; k < 70; k++) {
				double way = at - k;
				if (way < 0 || way > SPAN * 2) {
					continue;
				}
				double x = way < SPAN ? LEFT + way : RIGHT - (way - SPAN);
				int y = way < SPAN ? TOP - 1 : BOTTOM;
				on.dot(x, y, k < 14 ? 9 : 8, k < 34 ? 1 : 1 - (k - 34) / 36.0);
				if (k < 4) {
					on.dot(x, y - 1, 9);
					on.dot(x, y + 1, 9);
				}
			}
		}
		if (broke < 800 && s.phase > 1 && s.phase <= s.bounds.length + 1) {
			double a = broke / 800;
			int color = a < .35 ? 9 : a < .7 ? 8 : 7;
			for (int i = 0; i < 16; i++) {
				double x = mark(s.phase - 2) + (rnd(i, 3) - .5) * 60 * a;
				double y = MIDDLE + (rnd(i, 4) - .5) * 62 * a;
				on.dot(x, y, color);
				if (i % 3 == 0 && a < .7) {
					on.dot(x, y + 1, color);
					on.dot(x, y - 1, color);
				}
			}
		}
	}

	private void ray(int x, int y, double a) {
		on.dot(x, y, a < .6 ? 9 : 8);
		if (a < .3) {
			on.dot(x - 1, y, 8);
			on.dot(x + 1, y, 8);
		}
	}

	/** Lost health comes apart in square slabs, which slide like the lids of a puzzle box, turn until they are thin, and go out. */
	private void slabs() {
		for (Moment.Hit lost : s.hits) {
			double wide = Math.max(4, lost.to() - lost.from());
			int count = (int) Math.ceil(wide / 11.5);
			double each = wide / count;
			for (int i = 0; i < count; i++) {
				// Some stay in one piece, the others break into four, or into two where there is no room for more.
				boolean whole = rnd(i, lost.seed()) > .5 && each > 7;
				for (int row = 0; row < (whole ? 1 : 2); row++) {
					for (int column = 0; column < (whole || each <= 7 ? 1 : 2); column++) {
						slab(lost, i, i * each, each, whole, column, row);
					}
				}
			}
		}
	}

	private void slab(Moment.Hit lost, int i, double at, double wide, boolean whole, int column, int row) {
		double a = (s.now - lost.at() - rnd(i * 4 + column + row * 2, lost.seed() + 5) * 130 - i * 12) / 760;
		if (a >= 1) {
			return;
		}
		int size = whole ? round(wide) : 5;
		boolean up = whole ? i % 2 != 0 : row == 0;
		double out = ease((a - .08) / .5);
		double side = ease((a - .34) / .5) * (6 + rnd(i, lost.seed() + 9) * 9) * (column > 0 || whole ? 1 : -.6);
		double thin = Math.cos(ease((a - .4) / .6) * Math.PI / 2);
		double cx = LEFT + lost.from() + (whole ? wide / 2 : column * 5 + 2.5) + at + (column > 0 ? 2 : -2) * out + side;
		double cy = MIDDLE + (whole ? 0 : row > 0 ? 2.5 : -2.5) + (up ? -out : out) * (whole ? 15 : 9 + rnd(i + column, lost.seed() + 3) * 8);
		double r = Math.max(.5, size / 2.0 * thin);
		int x = round(cx - r);
		int y = round(cy - size / 2.0);
		int w = Math.max(1, round(r * 2));
		int color = a < .16 ? 9 : a < .6 ? 8 : a < .82 ? 7 : 5;
		int sign = color > 7 ? 7 : 5;
		on.box(x - 1, y - 1, w + 2, size + 2, 0);
		on.box(x, y, w, size, color);
		on.box(x + 1, y + 1, w - 2, size - 2, a < .16 ? 8 : 1);
		if (w <= 3) {
			return;
		}
		if (size <= 7) {
			on.dot(x + w / 2, y + size / 2, sign);
			return;
		}
		for (int k = -3; k <= 3; k++) {
			if (Math.abs(k * thin) < w / 2.0 - 1) {
				on.dot(round(cx + k * thin - .5), cy + 3 - Math.abs(k), sign);
				on.dot(round(cx + k * thin - .5), cy - 3 + Math.abs(k), sign);
			}
		}
		on.dot(cx - .5, cy, color);
	}

	/** Bits that leave the front, stars that come and go along the frame, and whatever a rage or a blow throws up. */
	private void air() {
		if (s.hp > 4 && s.hp < SPAN) {
			Sparks.spray(7, t, 1500, (i, age, u, v) -> on.dot(front + 1 + age * 15, TOP + 1 + u * 8, i % 2 != 0 ? 8 : 7, 1 - age));
		}
		Sparks.spray(7, t, 2300, (i, age, u, v) -> {
			double x = LEFT + u * SPAN;
			int y = i % 2 != 0 ? TOP - FRAME - 5 - i % 3 : BOTTOM + FRAME + 4 + i % 3;
			double k = Sparks.bell(age);
			if (i % 2 == 0 && x > LEFT + 20 && x < LEFT + 114) {
				return;
			}
			if (k > .85) {
				on.cross(x, y, 8);
			}
			if (k > .4) {
				on.dot(x, y, k > .85 ? 9 : 7);
			}
		});
		if (s.enraged) {
			Sparks.spray(30, s.now, 1100, (i, age, u, v) ->
					on.dot(LEFT + u * SPAN + Math.sin(age * 6 + i) * 3, TOP - 4 - age * 20, v > .6 ? 9 : 8, 1.1 - age));
		}
		if (hit < 520) {
			double a = hit / 520;
			for (int i = 0; i < 12; i++) {
				double turn = i * .524 + s.seed;
				double r = 3 + a * (13 + rnd(i, s.seed) * 12);
				on.dot(front + Math.cos(turn) * r, MIDDLE + Math.sin(turn) * r * .9, a < .4 ? 9 : a < .7 ? 8 : 7);
				if (a < .3) {
					on.dot(front + Math.cos(turn) * (r - 1.5), MIDDLE + Math.sin(turn) * (r - 1.5) * .9, 8);
				}
			}
		}
	}

	/** Her end: the bar shuts like an eye, and the line that is left runs back into a point. */
	private void shut() {
		double shut = ease(s.gone / .26);
		double run = ease((s.gone - .2) / .34);
		double end = REACH - (REACH - HEAD_X) * run;
		byte[] old = on.lift();
		for (int x = START; x < end; x++) {
			double side = (x - START - HALF) / (double) HALF;
			double high = 27 * (1 - shut) * (1 - shut * Math.min(1, side * side));
			if (high > .7) {
				for (int y = (int) Math.ceil(MIDDLE - high); y <= MIDDLE + high; y++) {
					copy(old, x, round(MIDDLE + (y - MIDDLE) / Math.max(.05, 1 - shut)), y, shut > .5 ? 2 : 0);
				}
			}
			if (shut > .3) {
				on.dot(x, MIDDLE, end - x < 60 ? 9 : 8);
				if (shut < .95) {
					on.dot(x, MIDDLE - 1, 7, .5);
					on.dot(x, MIDDLE + 1, 7, .5);
				}
			}
		}
		for (int r = 0; run > 0 && run < 1 && r < 6; r++) {
			spike(end, MIDDLE, r, r < 3 ? 9 : 8);
		}
	}

	/** The ends of a cross with arms of the length {@code r}. */
	private void spike(double x, double y, int r, int color) {
		on.dot(x + r, y, color);
		on.dot(x - r, y, color);
		on.dot(x, y + r, color);
		on.dot(x, y - r, color);
	}

	// ---- her head ----

	private void head() {
		int cx = headX(hit);
		int cy = headY(come < 1 || s.gone > 0);
		// One part after another comes out when she enters, and goes at her end.
		double born = come < 1 ? come / .7 : 9;
		double out = Math.clamp((s.gone - .5) / .42, 0, 1);
		collar(cx, cy, born, out);
		crown(cx, cy, born, out);
		disc(cx, cy, born, out);
		double lid = (hit < 340 ? 1.32 - .3 * (hit / 340) : s.groggy ? .5 + .12 * Math.sin(s.now / 230)
				: (1 - blink()) * (broke < 420 ? 1 - Sparks.bell(broke / 420) : 1) * (s.enraged ? .82 : 1))
				* (come < 1 ? ease((come - .6) / .3) : 1) * (1 - ease(s.gone / .2)) * (1 - sleep);
		if (lid > .12) {
			gaze(cx, cy, lid);
		}
		// Shut, the eye is the line of light, which runs on past the ring on both sides.
		double line = come < 1 ? Math.min(1, come / .12) : 1 - ease((s.gone - .34) / .2);
		for (int x = -19; x <= 16; x++) {
			int far = Math.abs(x);
			if (far <= 18 * line && (far < RING ? lid <= .12 : far > RING + 1)) {
				on.dot(cx + x, cy + round(-x * TILT), far < 10 ? 9 : far < 17 ? 8 : 7);
			}
		}
	}

	/** Thin fins round the lower half, like the collar of an old queen's dress. */
	private void collar(int cx, int cy, double born, double out) {
		loose.clear();
		for (int i = 0; i < 7; i++) {
			if (born >= .3 + i * .06 && out <= .1 + i * .1) {
				fin(cx, cy, Math.PI + (i - 3) * .3 + Math.sin(t / 700 + i) * .02, RING + 9 + Math.abs(i - 3) * .8, i < 3 ? -1 : 1);
			}
		}
		on.lay(loose);
	}

	private void fin(int cx, int cy, double turn, double end, int way) {
		double sin = Math.sin(turn);
		double cos = Math.cos(turn);
		int start = RING + 3;
		int reach = (int) Math.ceil(end) + 2;
		for (int y = -reach; y <= reach; y++) {
			for (int x = -reach; x <= reach; x++) {
				double along = x * sin - y * cos;
				double across = (x * cos + y * sin) * way;
				double k = (along - start) / (end - start);
				double half = .5 + k * 1.35;
				double tip = k + across * .13;
				if (along >= start && along <= end && Math.abs(across) <= half && tip <= .96) {
					loose.dot(cx + x, cy + y, tip > .8 ? 8 : across < .9 - half ? 7 : k > .5 ? 4 : 3);
				}
			}
		}
	}

	/** Twelve crystals, one for every hour. They go dark with her health, an hour at a time. */
	private void crown(int cx, int cy, double born, double out) {
		loose.clear();
		for (int i = 0; i < 12; i++) {
			if (born < .25 + i * .045 || out > .08 + i * .075) {
				continue;
			}
			double ring = ring(i);
			double turn = (i - 5.5) * .213 * (s.groggy ? 1.16 : 1) + (s.groggy ? Math.sin(s.now / 260 + i * 1.3) * .05 : 0);
			double from = RING + 3 + torn * 2 + ring * 2 + jolt * 2 - (s.groggy ? 1.5 : 0) + (s.enraged ? Math.sin(s.now / 60 + i * 2) * .7 : 0);
			boolean glint = wrap(t / 2600 - i / 12.0, 1.6) < .09;
			crystal(cx, cy, turn, from, CROWN[i], i < s.hp / SPAN * 12 - .5, ring > .15 || glint || hit < 120 ? 1 : 0);
		}
		on.lay(loose);
	}

	/** One facet in the light, one in the shade, and a thin bright spine. */
	private void crystal(int cx, int cy, double turn, double from, double length, boolean lit, int up) {
		double sin = Math.sin(turn);
		double cos = -Math.cos(turn);
		// It is drawn row by row, or column by column where it lies flat.
		boolean steep = Math.abs(cos) >= Math.abs(sin);
		double step = steep ? Math.abs(cos) : Math.abs(sin);
		int steps = round(length * step);
		for (int k = 0; k <= steps; k++) {
			double a = (double) k / steps;
			int x = round(cx + sin * (from + k * (1 / step)));
			int y = round(cy + cos * (from + k * (1 / step)));
			int dx = steep ? 1 : 0;
			int dy = steep ? 0 : 1;
			if (a > .12 && a < .68) {
				loose.dot(x + dx, y + dy, lit ? 7 + up : 4 + up * 3);
			}
			if (a > .2 && a < .52) {
				loose.dot(x - dx, y - dy, lit ? 8 + up : 5 + up * 3);
			}
			loose.dot(x, y, lit ? a > .15 && a < .8 ? 9 : 8 + up : 5 + up * 3);
		}
	}

	/** The black sun and its ring, on which one sees how far she is from reeling: it closes like the hand of a clock goes round. */
	private void disc(int cx, int cy, double born, double out) {
		for (int y = -RING - 1; y <= RING + 1; y++) {
			for (int x = -RING - 1; x <= RING + 1; x++) {
				if (round(Math.hypot(x, y)) <= RING + (out > 0 ? 0 : 1) && born > .02) {
					on.dot(cx + x, cy + y, 0, out > .8 ? 1 - (out - .8) * 5 : 1);
				}
			}
		}
		boolean beat = s.groggy && floor(s.now / 130) % 2 != 0;
		double spark = wrap(t / 5200, 1);
		for (Spot spot : CIRCLE) {
			double a = spot.turn();
			if (torn >= 1 || a > born * 1.6 || a < out * 1.15 || torn > 0 && Math.abs(wrap(a * 12 + .5, 1) - .5) > .5 - torn * .5) {
				continue;
			}
			boolean closed = a < stagger;
			boolean near = Math.min(wrap(a - spark, 1), wrap(spark - a, 1)) < .06;
			on.dot(cx + spot.x(), cy + spot.y(), closed || near || hit < 140 || beat ? 9 : 8);
			if (closed && torn <= 0) {
				double wider = (RING + 1.0) / RING;
				on.dot(cx + round(spot.x() * wider), cy + round(spot.y() * wider), beat ? 9 : 8);
			}
		}
		for (int i = 0; torn > 0 && i < 12; i++) {
			if (i / 12.0 >= out * 1.15) {
				tongue(cx, cy, i, i / 12.0 < stagger);
			}
		}
		if (stagger > .01 && stagger < .995 && born >= 1 && out <= 0) {
			for (int r = RING - 2; r <= RING + 3; r++) {
				around(cx, cy, stagger * TAU, r, 9);
			}
		}
	}

	/** In the last quarter the ring breaks into twelve tongues of light. */
	private void tongue(int cx, int cy, int i, boolean closed) {
		double length = (4 + Math.sin(t / 130 + i * 2.4) * 1.1 + (i % 3 == 0 ? 1.2 : 0)) * torn;
		for (double u = 0; u <= 1; u += .03) {
			double turn = (i + .06 + u * .86) / 12 * TAU;
			double r = RING + length * Math.pow(u, 2.4);
			around(cx, cy, turn, r, u < .5 ? 9 : u < .82 ? 8 : 7);
			if (u < .7) {
				around(cx, cy, turn, r + .9, u < .35 ? 8 : 7);
			}
			if (closed && u < .6) {
				around(cx, cy, turn, r - 1, 9);
			}
		}
	}

	/** The pixel at an angle, clockwise from the top, and a distance from the middle of her head. */
	private void around(int cx, int cy, double turn, double r, int color) {
		on.dot(round(cx + Math.sin(turn) * r), round(cy - Math.cos(turn) * r), color);
	}

	/** Her open eye, with the two hands of a clock in the iris that move a step at a time. */
	private void gaze(int cx, int cy, double lid) {
		Lids lids = new Lids(lid * 6.4, lid * 5.1);
		double look = look(hit);
		int ix = round(look);
		int iy = round(-look * TILT - .3);
		int wide = hit < 340 ? 3 : 4;
		eye(cx, cy, lids, lid > .6, 5, (x, y, shade) -> {
			double far = Math.hypot(x - ix, y - iy);
			int r = round(far);
			return r == wide ? x == ix || y == iy ? 9 : 8 : r < wide ? 0 : shade ? 2 : grain(x, y) < 1.25 - (far - wide) / 5 ? 5 : 3;
		});
		double turn = broke < 1300 ? ease(broke / 1300) * 2 : floor(t / 620) / 12.0;
		clockHand(cx, cy, lids, ix, iy, turn, wide - 1, 9);
		clockHand(cx, cy, lids, ix, iy, turn / 12 + .13, wide - 2, 8);
	}

	private void clockHand(int cx, int cy, Lids lids, int ix, int iy, double turn, int length, int color) {
		for (double r = 0; r <= length; r += .5) {
			int x = round(ix + Math.sin(turn * TAU) * r);
			int y = round(iy - Math.cos(turn * TAU) * r);
			if (lids.show(x, y)) {
				on.dot(cx + x, cy + y, r == 0 ? 9 : color);
			}
		}
	}

	/** The last of her light: a point that shines once more and is gone. */
	private void dying() {
		if (s.gone > .5 && s.gone < .98) {
			double r = 1 + 7 * Sparks.bell((s.gone - .5) / .48);
			for (int i = 0; i < r; i++) {
				spike(HEAD_X, HEAD_Y, i, i < r * .5 ? 9 : 8);
			}
		}
	}

	/** Small stars go round her head while she reels. */
	private void stars() {
		for (int i = 0; i < 4; i++) {
			double turn = s.now / 330 + i * 1.57;
			if (Math.sin(turn) > -.75) {
				int x = round(HEAD_X + Math.cos(turn) * 21);
				int y = round(HEAD_Y - 19 + Math.sin(turn) * 4);
				on.cross(x, y, 8);
				on.dot(x, y, 9);
			}
		}
	}
}
