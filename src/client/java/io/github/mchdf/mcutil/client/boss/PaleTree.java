package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.HEIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.SPAN;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.mix;
import static io.github.mchdf.mcutil.client.boss.Tint.pick;

/**
 * 창백한 고목: a pale branch full of resin. A heart glows above every phase that is still to come, and eyes open
 * in the bark.
 */
final class PaleTree extends Skin {
	private static final int[] RESIN = {0xFFB04A, 0xFB9430, 0xEE7A1C, 0xD96412, 0xB94C0C};
	/** Where twigs grow from the branch, and which way they point. */
	private static final int[][] TWIGS = {{LEFT + 18, -7, -4}, {LEFT + 77, 6, -6}, {LEFT + 132, -5, -5}, {LEFT + 183, 8, -4}};
	/** Hanging moss: its place and length. */
	private static final int[][] MOSS = {{RIGHT + 18, TOP - 5, 12}, {RIGHT + 11, TOP + 14, 7}, {LEFT + 150, BOTTOM + 4, 6},
			{LEFT + 168, BOTTOM + 4, 5}, {LEFT + 8, BOTTOM + 4, 7}};
	/** The eyes and how far each lags behind the first, in milliseconds. */
	private static final int[][] EYES = {{LEFT + 35, 0}, {LEFT + 108, 1300}, {LEFT + 200, 2500}};
	private static final String HEART = ".hh.hh.. hHhhhhh. hhhhhhh. .hhhhh.. ..hhh... ...h....";
	private static final Stamp HEART_SHAPE = Stamp.of(HEART, 'h', 0, 'H', 0);
	private static final Stamp DEAD_HEART = Stamp.of(HEART, 'h', 0x4A413E, 'H', 0x6B605C);

	PaleTree() {
		color = 0xFFB56B;
		collar = new int[] {0xF1ECE6, 0xBDB2AB, 0x5C5350};
		pit = 0x241C1A;
		ghost = 0xFFF0D2;
		headX = 22;
		headY = 31;
		face = new Face(14, 14, 3).from("creaking/creaking", 64).mirrored(46, 37, 6, 3, 4, 0)
				.part(34, 12, 9, 14, -5, -1).part(12, 40, 9, 14, 10, 0).part(34, 37, 6, 3, 4, 0).part(6, 6, 6, 10, 4, 3)
				.from("creaking/creaking_eyes", 64).part(6, 6, 6, 10, 4, 3);
		bits = new Stamp[] {Stamp.of("ww. .ww", 'w', 0xDDE2D6), Stamp.of(".o. oOo ooo", 'o', 0xFB9430, 'O', 0xFFE2A0),
				Stamp.of("w", 'w', 0xF1ECE6), Stamp.of("o", 'o', 0xFFB04A)};
		gravity = 46;
		ending = Ending.CRUMBLE;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		for (int x = LEFT - 14; x < RIGHT + 6; x++) {
			bark(on, x, true);
			bark(on, x, false);
		}
		for (int[] twig : TWIGS) {
			twig(on, twig[0], TOP - 4, twig[0] + twig[1], TOP - 5 + twig[2]);
			twig(on, twig[0] + twig[1] * .5, TOP - 5 + twig[2] * .5, twig[0] + twig[1] * .5 + 3, TOP - 8 + twig[2] * .5);
		}
		twig(on, RIGHT + 4, TOP + 1, RIGHT + 13, TOP - 6);
		twig(on, RIGHT + 13, TOP - 6, RIGHT + 20, TOP - 7);
		twig(on, RIGHT + 12, TOP - 6, RIGHT + 14, TOP - 12);
		twig(on, RIGHT + 4, TOP + 8, RIGHT + 14, TOP + 14);
		twig(on, RIGHT + 14, TOP + 14, RIGHT + 20, TOP + 13);
		twig(on, RIGHT + 4, TOP + 5, RIGHT + 21, TOP + 3);
		on.box(RIGHT, TOP - 1, 5, 12, 0xBDB2AB);
		on.box(RIGHT + 4, TOP + 1, 2, 8, 0xA89D97);
		for (int i = 0; i < MOSS.length; i++) {
			int length = MOSS[i][2];
			for (int k = 0; k < length; k++) {
				int x = MOSS[i][0] + round(Math.sin(t / 600 + i + k * .3) * k * .13);
				on.dot(x, MOSS[i][1] + k, k % 3 != 0 ? 0xB9BFB2 : 0xDDE2D6);
				if (k < length - 3) {
					on.dot(x + 2, MOSS[i][1] + k, k % 3 != 0 ? 0x99A094 : 0xB9BFB2);
				}
			}
		}
		for (int i = 0; i < s.bounds.length; i++) {
			heart(on, LEFT + round(s.bounds[i] * SPAN) - 4, s.phase <= i + 1, .75 + .25 * Math.sin(t / 260 + i));
		}
	}

	private static void bark(Sheet on, int x, boolean above) {
		int high = 3 + round(soft(x / 8.0, above ? 1 : 4) * 3);
		for (int k = 0; k < high; k++) {
			double grain = rnd(x / 4, k + (above ? 0 : 20));
			on.dot(x, above ? TOP - 1 - k : BOTTOM + k, k == 0 ? 0x5C5350 : k == high - 1 ? above ? 0xF1ECE6 : 0x7E7470
					: grain > .7 ? 0xA89D97 : grain > .16 ? 0xD3CAC3 : 0xBDB2AB);
		}
	}

	private static void twig(Sheet on, double x, double y, double u, double v) {
		on.line(x, y, u, v, 0xD3CAC3, 2);
		on.line(x, y, u, v, 0xF1ECE6);
	}

	private static void heart(Sheet on, int x, boolean alive, double glow) {
		on.box(x - 1, TOP - 11, 10, 9, 0xA89D97);
		on.box(x, TOP - 12, 8, 1, 0xF1ECE6);
		if (!alive) {
			DEAD_HEART.draw(on, x, TOP - 10);
			return;
		}
		int beating = mix(0xB4480C, 0xFF9A2E, glow);
		for (int j = 0; j < 6; j++) {
			for (int i = 0; i < 8; i++) {
				if (HEART_SHAPE.has(i, j)) {
					on.dot(x + i, TOP - 10 + j, i == 1 && j == 1 ? 0xFFE9B8 : beating);
				}
			}
		}
	}

	@Override
	void over(Sheet on, double t, Moment s) {
		for (int[] eye : EYES) {
			double k = s.jolt() > 0 ? 800 : (t + eye[1]) % 4200;
			if (k > 2600) {
				continue;
			}
			int open = k < 160 || k > 2440 ? 1 : 2;
			for (int x = eye[0]; x <= eye[0] + 6; x += 6) {
				on.box(x - 1, TOP - 4, 5, 3, 0x3A302D);
				on.box(x, TOP - (open > 1 ? 4 : 3), 3, open, 0xFF8A1E);
				on.dot(x + 1, TOP - 3, 0xFFE9B8);
			}
		}
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		if (Math.abs(soft(x / 12.0 + t / 5200, y / 4.0 + 3) - .5) < .035) {
			return 0xFFE2A0;
		}
		return y == 1 && x % 47 < 13 ? 0xFFF4D6 : pick(RESIN, y / 10.0 + (soft(x / 19.0 - t / 3800, y / 5.0) - .5) * .5);
	}

	@Override
	double edge(int y, double t, Moment s) {
		return 4.5 - (y - 5) * (y - 5) * .3 + Math.sin(t / 900) * .8;
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(8, t, 4600, (i, age, u, v) -> {
			double x = LEFT + u * SPAN + Math.sin(age * 9 + i) * 7;
			double y = TOP - 9 + age * 36;
			if (age < .3 || y > BOTTOM + 3) {
				on.dot(x, y, 0xDDE2D6, 1 - age * .7);
				on.dot(x + 1, y, 0xB9BFB2, 1 - age * .7);
			}
		});
	}

	/** The heart above this mark bursts, and roots reach up around the bar. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		for (int i = 0; i < 9; i++) {
			double high = 30 * Math.pow(Sparks.bell(a * 1.25 - rnd(i, 12) * .25), .7);
			int root = 44 + i * 26;
			for (int k = 0; k < high; k++) {
				int x = root + round(Math.sin(k * .3 + i * 2) * 3);
				int y = HEIGHT - 14 - k;
				on.dot(x, y, 0xF1ECE6);
				on.dot(x + 1, y, 0xBDB2AB);
				if (high - k > 5) {
					on.dot(x + 2, y, 0x7E7470);
				}
				if (k % 9 == 7) {
					on.line(x, y, x + (k % 2 != 0 ? 5 : -4), y - 4, 0xD3CAC3);
				}
			}
		}
		double r = 6 + a * 40;
		for (int k = 0; k < 40; k++) {
			on.dot(mark + Math.cos(k * .157) * r, TOP - 6 + Math.sin(k * .157) * r * .7, k % 2 != 0 ? 0xFFE2A0 : 0xFF9A2E, 1 - a);
		}
		Sparks.toss(on, this, 34, a, s.seed, mark - 6, mark + 6, 74, 50);
		return 0;
	}
}
