package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.DEPTH;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;

/** 회오리 술사: wind, two ribbons and a curl instead of a frame. */
final class GaleCaster extends Skin {
	GaleCaster() {
		color = 0xC9DCFF;
		collar = new int[] {0xC3D3FF, 0x93A9E8, 0x39457F};
		pit = 0x1B2136;
		ghost = 0xFFFFFF;
		headX = 24;
		headY = 31;
		face = new Face(10, 8, 3)
				.from("breeze/breeze", 32).part(8, 8, 8, 8, 1, 0)
				.from("breeze/breeze_eyes", 32).part(8, 8, 8, 8, 1, 0)
				.from("breeze/breeze", 32).part(8, 28, 10, 3, 0, 3)
				.from("breeze/breeze_eyes", 32).part(8, 28, 10, 3, 0, 3);
		bits = new Stamp[] {Stamp.of("wwww", 'w', 0xFFFFFF), Stamp.of("bbb", 'b', 0xC3D3FF), Stamp.of(".ww w..", 'w', 0xDCE8FF)};
		gravity = -14;
		ending = Ending.BLOW;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		for (int x = LEFT - 14; x < RIGHT + 5; x++) {
			ribbon(on, x, TOP - 2.5 + Math.sin(x * .085 - t / 190) * 1.5, t, true);
			ribbon(on, x, BOTTOM + 1.5 + Math.sin(x * .085 - t / 190 + 2) * 1.5, t, false);
		}
		for (double a = 0; a < 15; a += .07) {
			double r = 1 + a * .78;
			double turn = a - t / 170;
			double x = RIGHT + 11 + Math.cos(turn) * r * .85;
			double y = TOP + 5 + Math.sin(turn) * r;
			int shade = a % 2.4 < .8 ? 0xFFFFFF : a % 2.4 < 1.6 ? 0xC3D3FF : 0x93A9E8;
			on.dot(x, y, shade);
			on.dot(x + 1, y, shade);
		}
	}

	private static void ribbon(Sheet on, int x, double middle, double t, boolean above) {
		for (int y = floor(middle - 2); y <= middle + 2; y++) {
			if (above ? y < TOP : y >= BOTTOM) {
				double k = soft(x / 9.0 - t / 90, y);
				on.dot(x, y, k > .66 ? 0xFFFFFF : k > .4 ? 0xC3D3FF : k > .2 ? 0x93A9E8 : 0x7583C4);
			}
		}
		on.dot(x, above ? TOP - 1 : BOTTOM, 0x39457F);
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		int row = floor(y / 1.4);
		double k = soft((x - t / (5 + rnd(row) * 5)) / 13, row * 7);
		return k > .78 ? 0xE6F4FF : k > .58 ? 0x8FD0FF : k > .36 ? 0x4FA0F0 : 0x2F78D8;
	}

	@Override
	double edge(int y, double t, Moment s) {
		return (rnd(floor(y / 1.4), floor(t / 130)) - .35) * (9 + 16 * s.jolt());
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(8, t, 700, (i, age, u, v) -> {
			double x = LEFT + s.hp + age * 26;
			int y = TOP + floor(u * DEPTH);
			for (int k = 0; k < 5; k++) {
				on.dot(x - k, y, 0xDCE8FF, (1 - age) * (1 - k / 5.0));
			}
		});
		Sparks.spray(6, t, 1600, (i, age, u, v) -> {
			for (int k = 0; k < 9; k++) {
				on.dot(40 + age * 235 - k, TOP - 9 + u * 30, 0xDCE8FF, .55 * Math.sin(age * 3.1) * (1 - k / 9.0));
			}
		});
	}

	/** A whirlwind walks along the bar. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		double at = 10 + a * 290;
		double strength = Math.min(1, 1.6 * Sparks.bell(a * .9 + .05));
		for (int y = 0; y < 66; y++) {
			double r = 3 + (66 - y) * .3;
			double middle = at + Math.sin(y * .09 - s.now / 90) * 5;
			for (double k = -r; k <= r; k++) {
				double q = soft(k / 5 + s.now / 38 + y * .2, floor(y / 2.5));
				boolean rim = Math.abs(k) > r - 1.5;
				if (q > .3 || rim) {
					on.dot(middle + k, y + k * k / r / r * -1.5, rim ? 0x93A9E8 : q > .7 ? 0xFFFFFF : q > .5 ? 0xDCE8FF : 0x8FA6EA,
							strength * (rim || q > .5 ? 1 : .6));
				}
			}
		}
		Sparks.toss(on, this, 16, a, s.seed, at - 30, at + 10, 40, 30);
		return 0;
	}
}
