package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MIDDLE;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.mix;
import static io.github.mchdf.mcutil.client.boss.Tint.pick;

/** 심연의 파수꾼: sculk and ribs. The health beats like a heart, and each beat runs down the bar. */
final class DeepWarden extends Skin {
	private static final int[] SOUL = {0x0E7F88, 0x13A2A6, 0x1DC4BF, 0x3FE6DB};
	/** The feelers at the end: where they start and how far they lean. */
	private static final int[][] FEELERS = {{-3, -9}, {2, -4}, {7, 4}, {12, 9}};

	DeepWarden() {
		color = 0x7DF5EC;
		collar = new int[] {0x1D6474, 0x0F3A48, 0x08222C};
		pit = 0x04141C;
		ghost = 0xE2FFFB;
		headX = 9;
		headY = 29;
		face = new Face(36, 19, 2).from("warden/warden", 128).part(52, 32, 16, 16, -6, -6).part(58, 0, 16, 16, 26, -6).part(10, 42, 16, 16, 10, 3)
				.from("warden/warden_bioluminescent_layer", 128).part(10, 42, 16, 16, 10, 3);
		bits = new Stamp[] {Stamp.of(".a. aAa .a.", 'a', 0x2BD6CF, 'A', 0xE8FFFC), Stamp.of("a", 'a', 0x5CF7EE),
				Stamp.of("bb bB", 'b', 0x0F3A48, 'B', 0x5CF7EE)};
		gravity = -20;
		ending = Ending.COLLAPSE;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		for (int x = LEFT - 14; x < RIGHT + 8; x++) {
			sculk(on, x, t, true);
			sculk(on, x, t, false);
		}
		for (int i = 0; i < 13; i++) {
			for (int k = 0; k < 9; k++) {
				int x = LEFT + 8 + i * 16 + round(k * k * .07);
				for (int y = TOP - 1 - k; y <= BOTTOM + k; y += BOTTOM - TOP + 1 + 2 * k) {
					on.dot(x, y, k > 6 ? 0x9FA38C : 0xE9E6C8);
					on.dot(x + 1, y, k > 6 ? 0x7D826E : 0xBDBB9C);
				}
			}
		}
		on.box(RIGHT, TOP - 1, 8, 12, 0x0F3A48);
		for (int i = 0; i < FEELERS.length; i++) {
			double x = RIGHT + 6;
			double y = TOP + FEELERS[i][0];
			for (int k = 0; k < 15; k++) {
				double next = TOP + FEELERS[i][0] + FEELERS[i][1] * k / 15.0 + Math.sin(t / 230 + i + k * .5) * k * .13;
				on.line(x, y, x + 1, next, k > 10 ? 0x9BFFF6 : k > 5 ? 0x2BD6CF : 0x14808A, k < 7 ? 2 : 1);
				x++;
				y = next;
			}
		}
	}

	private static void sculk(Sheet on, int x, double t, boolean above) {
		int high = 4 + round(soft(x / 10.0, above ? 3 : 8) * 2.4);
		for (int k = 0; k < high; k++) {
			double grain = rnd(x, k + (above ? 0 : 30));
			double glow = grain > .93 ? .5 + .5 * Math.sin(t / 420 + grain * 900) : 0;
			on.dot(x, above ? TOP - 1 - k : BOTTOM + k, glow > .3 ? mix(0x0F4A57, 0x5CF7EE, glow) : k == high - 1 ? above ? 0x1D6474 : 0x0A2530
					: grain > .5 ? 0x0F3A48 : 0x0B2C38);
		}
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		double beat = t % 1150;
		double at = beat < 500 ? beat * .52 : (beat - 260) * .52;
		double wave = beat < 760 ? Math.max(0, 1 - Math.abs(x - at) / 16) : 0;
		double all = Math.max(0, 1 - beat / 260) + Math.max(0, 1 - Math.abs(beat - 330) / 150) * .7;
		double n = soft(x / 9.0 + t / 2100, y / 3.0 - t / 1700);
		return mix(pick(SOUL, n * .9 + .1 - Math.abs(y - 4.5) * .06), 0xE8FFFC, Math.min(.9, wave * .75 + all * .28));
	}

	@Override
	double edge(int y, double t, Moment s) {
		return (rnd(y, floor(t / 160)) - .5) * (6 + 12 * s.jolt());
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(12, t, 1800, (i, age, u, v) -> {
			double x = LEFT + s.hp + age * 14 * u;
			double y = TOP + 2 + u * 6 - age * 14;
			on.dot(x, y, 0x5CF7EE, 1 - age);
			if (i % 3 == 0) {
				on.dot(x + 1, y, 0x5CF7EE, 1 - age);
				on.dot(x, y + 1, 0x5CF7EE, 1 - age);
				on.dot(x + 1, y + 1, 0x5CF7EE, 1 - age);
			}
		});
	}

	/** Sonic boom: rings leave the face and cross the whole bar. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		for (int i = 0; i < 5; i++) {
			double q = a * 1.7 - i * .16;
			if (q <= 0 || q >= 1) {
				continue;
			}
			double at = 34 + q * 250;
			double r = 9 + q * 24;
			for (int k = -40; k <= 40; k++) {
				double turn = k / 40.0 * 1.45;
				for (int j = 0; j < 3; j++) {
					on.dot(at + Math.cos(turn) * r * .55 - j, MIDDLE + Math.sin(turn) * r, j != 0 ? 0x2BD6CF : 0xE8FFFC, (1 - q * .7) * (j > 1 ? .5 : 1));
				}
			}
		}
		return a < .5 ? round(Math.sin(a * 36) * .9 * (1 - a * 2)) : 0;
	}
}
