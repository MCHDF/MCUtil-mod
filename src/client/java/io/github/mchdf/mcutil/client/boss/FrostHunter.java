package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.lit;
import static io.github.mchdf.mcutil.client.boss.Tint.pick;

/** 서리 사냥꾼: ice, with spikes on top, icicles below and a crystal for a tip. It does not flow, it glints and cracks. */
final class FrostHunter extends Skin {
	private static final int[] ICE = {0xF2FCFF, 0xC4EBFF, 0x93CFF5, 0x6AAFE4};
	private static final int[] HEALTH = {0x9FE0FF, 0x7CCBFA, 0x5DB4F0, 0x479ADD};
	private static final int[] FRONT = {0, 2, 5, 3, 1, 4, 6, 3, 1, 0};
	/** The crystals of the tip: how far off the middle, half their height and their length. */
	private static final int[][] TIP = {{0, 5, 21}, {-7, 3, 13}, {8, 3, 12}, {-12, 2, 7}, {13, 2, 7}};
	private static final int[][] CRACKS = {{-3, 2, -13, 4}, {-13, 4, -18, 1}, {-13, 4, -20, 8}, {-4, 7, -10, 9}};

	FrostHunter() {
		color = 0xBDEBFF;
		collar = new int[] {0xE6F8FF, 0x93CFF5, 0x3F7DB5};
		pit = 0x142437;
		ghost = 0xFFFFFF;
		headX = 25;
		headY = 31;
		face = new Face(8, 8, 3).from("skeleton/stray", 64).part(8, 8, 8, 8, 0, 0)
				.from("skeleton/stray_overlay", 64).part(8, 8, 8, 8, 0, 0);
		bits = new Stamp[] {Stamp.of(".i iI I.", 'i', 0xF2FCFF, 'I', 0x93CFF5), Stamp.of("i.. iI. .iI", 'i', 0xE6F8FF, 'I', 0x6AAFE4),
				Stamp.of("i", 'i', 0xFFFFFF)};
		gravity = 78;
		ending = Ending.SHATTER;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		int x = LEFT - 6;
		for (int i = 0; x < RIGHT - 2; i++) {
			int wide = 4 + floor(rnd(i, 1) * 5);
			double high = 2 + rnd(i, 2) * 7;
			for (int a = 0; a < wide; a++) {
				int tall = round(high * (1 - Math.abs(a - wide * .4) / (wide * .62)));
				for (int k = 0; k < tall; k++) {
					on.dot(x + a, TOP - 5 - k, a < wide * .4 ? 0xE6F8FF : 0x86C5F0);
				}
			}
			double hanging = rnd(i, 3) * 6;
			for (int a = 0; a < 3; a++) {
				for (int k = 0; k < hanging - Math.abs(a - 1) * 2; k++) {
					on.dot(x + a, BOTTOM + 4 + k, a != 0 ? 0x86C5F0 : 0xE6F8FF);
				}
			}
			x += wide + floor(rnd(i, 4) * 4);
		}
		on.rails(4, LEFT - 12, RIGHT + 2, (px, y, row, above) -> on.dot(px, y, row == 0 ? 0x3F7DB5 : pick(ICE, (px * 2 + y * 3) % 23 / 23.0)));
		for (int[] crystal : TIP) {
			int length = crystal[2];
			for (int i = 0; i < length; i++) {
				double r = i < length * .55 ? crystal[1] : crystal[1] * (1 - (i - length * .55) / (length * .45));
				for (int j = -round(r); j <= r; j++) {
					on.dot(RIGHT + 1 + i, TOP + 5 + crystal[0] + j + round(crystal[0] * i / 40.0), j < 0 ? 0xE6F8FF : j != 0 ? 0x7DBDEC : 0xB5E2FF);
				}
			}
		}
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		double glint = (x + y * 2 - t / 9) % 150;
		if (glint > -4 && glint < 0 || glint > 146) {
			return 0xFFFFFF;
		}
		int ice = pick(HEALTH, rnd(floor((x + y * 1.6) / 7), Math.floorDiv(x - y, 13)));
		return y < 1 ? lit(ice, 1.35) : ice;
	}

	@Override
	double edge(int y, double t, Moment s) {
		return FRONT[y] - 2;
	}

	@Override
	void over(Sheet on, double t, Moment s) {
		double x = LEFT + s.hp;
		for (int[] crack : CRACKS) {
			if (x + crack[2] > LEFT) {
				on.line(x + crack[0], TOP + crack[1], x + crack[2], TOP + crack[3], 0xE9F8FF);
			}
		}
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(16, t, 4200, (i, age, u, v) -> {
			double x = LEFT - 10 + u * 230 + Math.sin(age * 7 + i) * 4;
			double y = 14 + age * 46;
			double strength = Math.sin(age * 3.1);
			on.dot(x, y, 0xFFFFFF, .85 * strength);
			if (i % 4 == 0) {
				on.dot(x + 1, y, 0xCFEFFF, .6 * strength);
				on.dot(x, y + 1, 0xCFEFFF, .6 * strength);
			}
		});
	}

	/** Spikes shoot out of the ice, stand, and burst. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		if (a >= .55) {
			Sparks.toss(on, this, 60, (a - .55) / .45, s.seed + 3, LEFT - 6, RIGHT + 8, 34, 58);
			return 0;
		}
		double grown = Math.min(1, a / .14);
		for (int i = 0; i < 30; i++) {
			double x = LEFT - 4 + i * 7.4;
			double high = (6 + rnd(i, 61) * 17) * grown;
			double wide = 3 + rnd(i, 62) * 2;
			for (int k = 0; k < high; k++) {
				double r = wide * (1 - k / high);
				for (double q = -r; q < r; q++) {
					double at = x + q + (rnd(i, 63) - .5) * k * .6;
					int ice = q < -r * .1 ? 0xF2FCFF : 0x86C5F0;
					on.dot(at, TOP - 4 - k, ice);
					on.dot(at, BOTTOM + 3 + k, ice);
				}
			}
		}
		if (a < .1) {
			on.recolor((px, y, rgb) -> Tint.mix(rgb, 0xFFFFFF, .6));
		}
		return 0;
	}
}
