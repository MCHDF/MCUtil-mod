package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.DEPTH;
import static io.github.mchdf.mcutil.client.boss.Sheet.HEIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MIDDLE;
import static io.github.mchdf.mcutil.client.boss.Sheet.REACH;
import static io.github.mchdf.mcutil.client.boss.Sheet.SPAN;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.lit;
import static io.github.mchdf.mcutil.client.boss.Tint.mix;

import io.github.mchdf.mcutil.client.pixel.Image;

/** Paints a boss bar: the skin's own parts and what all bars have in common, in the order that lets them cover each other. */
final class Painter {
	private static final int INK = 0x120A0D;
	private static final int BONE = 0xE4D6C0;
	private static final int GOLD = 0xFFD66B;

	/** The stagger gauge with its outline, which stays readable whatever happens over it. */
	private static final int GAUGE_X = LEFT + 25;
	private static final int GAUGE_Y = BOTTOM + 10;
	private static final int GAUGE_WIDTH = 86;
	private static final int GAUGE_HEIGHT = 9;
	private static final int GAUGE_LENGTH = 78;
	/** How far the bar has to unfold. */
	private static final int UNFOLDED = 240;

	private final Sheet on;
	private final Skin skin;
	private final Image face;
	private final int[] gauge = new int[GAUGE_WIDTH * GAUGE_HEIGHT];
	private final int[] before = new int[Sheet.WIDTH * HEIGHT];

	Painter(Sheet on, Skin skin, Image face) {
		this.on = on;
		this.skin = skin;
		this.face = face;
	}

	/** {@code t} is the skin's own time, see {@link Moment#now}. */
	void paint(double t, Moment s) {
		on.clear();
		skin.body(on, t, s);
		collar();
		trough();
		health(t, s);
		shield(t, s);
		marks(s);
		skin.over(on, t, s);
		gauge(s);
		head(s);
		unfold(s.open);
		boolean surging = s.surge() < 1;
		// A dark line and then a bright one, so the bar stands out on any wall.
		on.outline(INK);
		on.outline(s.surge() < .09 ? 0xFFFFFF : s.enraged && floor(s.now / 240) % 2 != 0 ? 0xFF4A4F : s.shield > 0 ? 0xDDF1FF : BONE);
		if (s.open >= 1) {
			skin.air(on, t, s);
		}
		int push = surging ? surge(s) : 0;
		if (s.enraged) {
			Sparks.spray(30, s.now, 1100, (i, age, u, v) -> on.dot(20 + u * 250 + Math.sin(age * 6 + i) * 3, TOP + 12 - age * 34,
					v > .6 ? 0xFFB09A : 0xFF4038, 1 - age));
		}
		splinters(s);
		reeling(s);
		brokenMark(s);
		stars(s);
		if (s.gone > 0) {
			skin.ending.play(on, s.gone);
		}
		if (!s.calm) {
			// The whole bar gives a small start when it is hit, and dips once when the boss reels.
			double hard = Math.min(1, .45 + (s.ghost - s.hp) / 60);
			int start = s.hit < 160 ? round(Math.sin(s.hit / 26) * 1.3 * hard * (1 - s.hit / 200)) : 0;
			on.shift(push + start, s.stunned < 300 ? round(Math.sin(s.stunned / 300 * Math.PI) * 2) : 0);
		}
	}

	private void collar() {
		if (skin.collar == null) {
			return;
		}
		for (int x = LEFT - 20; x < LEFT - 1; x++) {
			for (int y = 0; y < DEPTH; y++) {
				boolean dark = x == LEFT - 2 || y > DEPTH - 3 || y >= 1 && (x + y * 3) % 11 == 0;
				on.dot(x, TOP + y, skin.collar[x != LEFT - 2 && y < 1 ? 0 : dark ? 2 : 1]);
			}
		}
	}

	private void trough() {
		on.box(LEFT - 1, TOP, SPAN + 2, DEPTH, skin.pit);
		on.box(LEFT, TOP, SPAN, 1, lit(skin.pit, .6));
	}

	private void health(double t, Moment s) {
		double wide = s.hp * s.open;
		double flash = s.broke < 140 ? .75 : s.hit < 90 ? .45 : 0;
		for (int y = 0; y < DEPTH; y++) {
			double front = wide <= 0 ? 0 : wide >= SPAN ? wide : wide + skin.edge(y, t, s) * Math.min(1, wide / 14);
			double end = Math.min(SPAN, Math.max(front, s.ghost * s.open));
			for (int x = 0; x < end; x++) {
				if (x >= front) {
					on.dot(LEFT + x, TOP + y, skin.ghost, .85);
					continue;
				}
				int color = skin.fill(x, y, t, s);
				if (s.enraged) {
					color = mix(color, 0xFF2A2A, .28 + .22 * Math.sin(s.now / 110 + x * .06));
				}
				if (s.groggy) {
					color = mix(color, 0xFFF1B0, .3 + .2 * Math.sin(s.now / 90));
				}
				on.dot(LEFT + x, TOP + y, flash > 0 ? mix(color, 0xFFFFFF, flash) : color);
			}
		}
	}

	/** The shield lies over the front end of the health. */
	private void shield(double t, Moment s) {
		if (s.shield <= 0) {
			return;
		}
		double wide = s.hp * s.open;
		int run = floor(t / 70);
		for (int x = Math.max(0, floor(wide - s.shield * SPAN)); x < wide; x++) {
			for (int y = 0; y < DEPTH; y++) {
				boolean rim = y < 1 || y == DEPTH - 1;
				on.dot(LEFT + x, TOP + y, rim || x > wide - 2 ? 0xFFFFFF : Math.floorMod(x + y - run, 8) < 2 ? 0xF4FBFF : 0xAFC6DA, rim ? 1 : .86);
			}
		}
	}

	/** Where a phase ends, a tooth reaches across the trough; it is broken once that phase is over. */
	private void marks(Moment s) {
		for (int i = 0; i < s.bounds.length; i++) {
			int x = LEFT + round(s.bounds[i] * SPAN) - 1;
			boolean broken = s.phase > i + 1;
			for (int k = 0; k < (broken ? 2 : 5); k++) {
				int wide = broken ? 2 - k : k < 2 ? 3 : k < 4 ? 2 : 1;
				for (int a = -1; a <= wide; a++) {
					int color = a < 0 || a == wide ? INK : broken ? 0x8D8074 : a != 0 ? 0xC9B79D : 0xF6EBD6;
					on.dot(x + a + (wide < 3 ? 1 : 0), TOP + k, color);
					on.dot(x + a + (wide < 3 ? 1 : 0), BOTTOM - 1 - k, color);
				}
			}
		}
	}

	/** The stagger gauge: the same small strip under every bar. */
	private void gauge(Moment s) {
		if (s.stagger < 0) {
			return;
		}
		int full = round(Math.min(1, s.stagger) * GAUGE_LENGTH);
		int left = LEFT + 29;
		int top = BOTTOM + 13;
		on.box(left - 2, top - 1, GAUGE_LENGTH + 4, 5, 0x2A1A1F);
		on.box(left, top, GAUGE_LENGTH, 3, 0x150B0F);
		on.box(left, top, full, 3, s.groggy && floor(s.now / 120) % 2 != 0 ? 0xFFF1B0 : 0xFFC93A);
		on.box(left, top, full, 1, 0xFFF1B0);
	}

	private void head(Moment s) {
		double tilt = s.calm ? 0 : s.groggy ? Math.sin(s.now / 420) * .22 : s.enraged ? Math.sin(s.now / 160) * .04 : 0;
		int jolt = s.hit < 260 && !s.calm ? round(-2 * (1 - s.hit / 260)) : 0;
		int sag = s.groggy ? round(2 + Math.sin(s.now / 260) * 1.4) : round(Math.sin(s.now / 520) * .8);
		int left = skin.headX - face.width() / 2 + jolt;
		int top = skin.headY - face.height() / 2 + round((1 - s.open) * -10) + sag;
		double rage = .18 + .12 * Math.sin(s.now / 110);
		for (int i = 0; i < face.width(); i++) {
			int lean = round((i - face.width() / 2.0) * tilt);
			for (int j = 0; j < face.height(); j++) {
				if (face.at(i, j) != 0) {
					on.box(left + i - 1, top + j + lean - 1, 3, 3, INK);
				}
			}
		}
		for (int i = 0; i < face.width(); i++) {
			int lean = round((i - face.width() / 2.0) * tilt);
			for (int j = 0; j < face.height(); j++) {
				int color = face.at(i, j);
				if (color == 0) {
					continue;
				}
				if (s.hit < 120) {
					color = mix(color, 0xFFFFFF, .5);
				}
				if (s.enraged) {
					color = mix(color, 0xFF2020, rage);
				}
				on.dot(left + i, top + j + lean, color);
			}
		}
	}

	/** While the bar unfolds, only the part already open is there. */
	private void unfold(double open) {
		for (int x = LEFT - 2 + floor(open * UNFOLDED) + 1; open < 1 && x < REACH; x++) {
			for (int y = 0; y < HEIGHT; y++) {
				on.erase(x, y);
			}
		}
	}

	private int surge(Moment s) {
		if (s.stagger >= 0) {
			for (int i = 0; i < gauge.length; i++) {
				gauge[i] = on.get(GAUGE_X + i % GAUGE_WIDTH, GAUGE_Y + i / GAUGE_WIDTH);
			}
		}
		System.arraycopy(on.argb, 0, before, 0, before.length);
		double mark = s.phase > 1 && s.bounds.length > 0 ? s.bounds[Math.min(s.phase, s.bounds.length + 1) - 2] : .5;
		int push = skin.surge(on, s.surge(), s, LEFT + mark * SPAN);
		if (s.raged < 1300) {
			for (int i = 0; i < before.length; i++) {
				if (on.argb[i] != before[i]) {
					on.argb[i] = 0xFF000000 | mix(on.argb[i], 0xFF2020, .45);
				}
			}
		}
		for (int i = 0; s.stagger >= 0 && i < gauge.length; i++) {
			if (gauge[i] != 0) {
				on.dot(GAUGE_X + i % GAUGE_WIDTH, GAUGE_Y + i / GAUGE_WIDTH, gauge[i]);
			}
		}
		return push;
	}

	/** Bits thrown off by a hit. */
	private void splinters(Moment s) {
		if (s.hit >= 720) {
			return;
		}
		double front = LEFT + s.hp;
		double lost = Math.max(6, s.ghost - s.hp);
		Sparks.toss(on, skin, 14 + Math.min(18, round(lost * .6)), s.hit / 720, s.seed, front - 4, front + lost, 52, skin.gravity < 0 ? 66 * .6 : 66);
		for (int k = 0; s.hit < 130 && k < 9; k++) {
			double x = Math.cos(k * .698 + s.seed) * (5 + s.hit / 11);
			double y = Math.sin(k * .698 + s.seed) * (5 + s.hit / 11);
			on.line(front + x * .5, MIDDLE + y * .5, front + x * 1.3, MIDDLE + y * 1.3, 0xFFFFFF);
		}
	}

	/** A burst from the head when the boss begins to reel. */
	private void reeling(Moment s) {
		if (s.stunned < 800) {
			Sparks.toss(on, skin, 26, s.stunned / 800, 77, skin.headX - 6, skin.headX + 6, 40, 52);
			double r = 6 + s.stunned / 20;
			for (int k = 0; s.stunned < 500 && k < 48; k++) {
				on.dot(skin.headX + Math.cos(k * .131) * r, skin.headY + Math.sin(k * .131) * r * .8, k % 3 != 0 ? GOLD : 0xFFFFFF, 1 - s.stunned / 500);
			}
		}
	}

	/** The pieces of a phase mark that just broke. */
	private void brokenMark(Moment s) {
		if (s.broke < 700 && s.phase > 1 && s.phase <= s.bounds.length + 1) {
			double x = LEFT + s.bounds[s.phase - 2] * SPAN;
			double a = s.broke / 700;
			for (int i = 0; i < 18; i++) {
				on.dot(x + (rnd(i, 3) - .5) * 46 * a, TOP + 5 + (rnd(i, 4) - .65) * 40 * a + 26 * a * a, i % 2 != 0 ? 0xF6EBD6 : 0xC9B79D, 1 - a * .8);
			}
		}
	}

	/** Stars circle the head for as long as the boss reels. */
	private void stars(Moment s) {
		for (int i = 0; s.groggy && i < 4; i++) {
			double turn = s.now / 330 + i * 1.57;
			if (Math.sin(turn) > -.75) {
				double x = skin.headX + Math.cos(turn) * 19;
				double y = skin.headY - face.height() / 2 - 2 + Math.sin(turn) * 4;
				on.box(x - 1, y, 3, 1, GOLD);
				on.box(x, y - 1, 1, 3, GOLD);
				on.dot(x, y, 0xFFFFFF);
			}
		}
	}
}
