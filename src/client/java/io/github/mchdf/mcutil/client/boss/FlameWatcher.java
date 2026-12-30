package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.lit;

/** 화염 감시자: fire. It climbs over the frame of nether brick, and rods circle the end as they circle the blaze. */
final class FlameWatcher extends Skin {
	FlameWatcher() {
		color = 0xFFC04A;
		collar = new int[] {0x8A3A34, 0x5E2024, 0x2A0E12};
		pit = 0x2A100C;
		ghost = 0xFFF6C8;
		headX = 25;
		headY = 31;
		face = new Face(8, 8, 3).from("blaze/blaze", 64).part(8, 8, 8, 8, 0, 0);
		bits = new Stamp[] {Stamp.of(".o. oyo .o.", 'o', 0xF87418, 'y', 0xFFFBD2), Stamp.of("yo", 'y', 0xFFE056, 'o', 0xF87418),
				Stamp.of("r", 'r', 0xFFAE2A)};
		gravity = -34;
		ending = Ending.BURN;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		on.rails(4, LEFT - 12, RIGHT + 14, (x, y, row, above) -> {
			int course = above ? row : row + 1;
			boolean joint = (x + (course % 4 < 2 ? 0 : 6)) % 12 == 0;
			on.dot(x, y, row == (above ? 3 : 0) ? above ? 0x8A3A34 : 0x4A181B : joint || course % 4 == 1 ? 0x2A0E12 : 0x5E2024);
		});
		on.box(RIGHT, TOP - 1, 14, 12, 0x3A1216);
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		double n = soft(x / 6.0, y / 3.4 + t / 170) * .62 + soft(x / 13.0 - t / 700, y / 6.0 + t / 260) * .38 + (y - 4) * .035;
		return n > .68 ? 0xFFFBD2 : n > .56 ? 0xFFE056 : n > .44 ? 0xFFAE2A : n > .32 ? 0xF87418 : 0xD8480F;
	}

	@Override
	double edge(int y, double t, Moment s) {
		return (soft(y / 2.0, t / 120) - .5) * (9 + 10 * s.jolt());
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		double jolt = s.jolt();
		double wave = s.wave();
		for (int x = 0; x < s.hp; x++) {
			double n = soft(x / 5.0, t / 190) * .6 + soft(x / 11.0, t / 330 + 9) * .4;
			double high = Math.max(0, n - .42 + jolt * .12) * 34;
			if (wave > 0) {
				// The big effect is a wall of fire running along the bar.
				double off = (x - wave * 270 + 25) / 20;
				high += 24 * (n + .3) * Math.exp(-off * off);
			}
			high *= Math.min(1, Math.min(x / 8.0, (s.hp - x) / 8));
			high = high > 15 ? 15 + (high - 15) * .3 : high;
			for (int k = 0; k < high; k++) {
				double a = k / high;
				on.dot(LEFT + x, TOP - 1 - k, a > .72 ? 0xD8480F : a > .45 ? 0xF87418 : a > .2 ? 0xFFAE2A : 0xFFE056, a > .72 ? .7 : .95);
			}
		}
		for (int i = 0; i < 5; i++) {
			rod(on, t, i);
		}
		Sparks.spray(12, t, 1500, (i, age, u, v) -> on.dot(LEFT + u * s.hp + Math.sin(age * 6 + i) * 3, TOP - 6 - age * 18, v > .5 ? 0xFFE056 : 0xF87418, 1 - age));
	}

	private static void rod(Sheet on, double t, int i) {
		double turn = t / 520 + i * 1.2566;
		double near = Math.sin(turn);
		int x = round(RIGHT + 6 + Math.cos(turn) * 11);
		int y = TOP - 4 + round(near * 3 + Math.sin(t / 300 + i * 2));
		for (int j = 0; j < 16; j++) {
			for (int a = 0; a < 4; a++) {
				boolean rim = j == 0 || j == 15 || a == 0 || a == 3;
				on.dot(x + a, y + j, rim ? 0x4A1D08 : lit(j < 6 ? 0xFFE056 : j < 11 ? 0xFFAE2A : 0xD8650F, near < 0 ? .62 : 1));
			}
		}
	}

	/** The wall of fire is in the flames themselves, see {@link #air}; sparks go with it. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		double at = 20 + a * 260;
		for (int i = 0; i < 46; i++) {
			double q = (a * 2.4 + rnd(i, 81)) % 1;
			on.dot(at - 34 + rnd(i, 82) * 60 + Math.sin(q * 7 + i) * 4, TOP - q * 34, q < .3 ? 0xFFFBD2 : q < .6 ? 0xFFAE2A : 0xF87418, 1 - q);
			on.dot(at - 30 + rnd(i, 83) * 56, BOTTOM + 4 + q * 18, 0xF87418, (1 - q) * .8);
		}
		return 0;
	}
}
