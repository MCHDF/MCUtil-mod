package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MIDDLE;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.SPAN;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.lit;
import static io.github.mchdf.mcutil.client.boss.Tint.mix;
import static io.github.mchdf.mcutil.client.boss.Tint.pick;

/** 늪지 마녀: a bottle on its side. The brew in it takes on the colours of the three potions she throws. */
final class SwampWitch extends Skin {
	private static final int[] BREW = {0xE07BFF, 0xC95CF0, 0xAE44D8, 0x9333BC};
	private static final int[] FUMES = {0x8FE06A, 0xC9C9D2, 0xFF6A72};
	private static final int[] POTIONS = {0x5FC23A, 0xB9B9C4, 0xF0404C};
	private static final int[] BURSTS = {92, 160, 226};

	SwampWitch() {
		color = 0xDE9BFF;
		collar = new int[] {0x9CC4CB, 0x4C6A74, 0x2F4650};
		pit = 0x20162B;
		ghost = 0xF6DCFF;
		headX = 25;
		headY = 24;
		face = new Face(10, 21, 2).from("witch/witch", 64).part(8, 8, 8, 10, 1, 10).part(26, 2, 2, 4, 4, 17).part(10, 74, 10, 2, 0, 9)
				// The crooked hat, tier by tier.
				.part(7, 83, 1, 4, 2, 5).part(8, 83, 6, 3, 3, 6).part(4, 91, 4, 1, 4, 2).part(4, 92, 4, 3, 3, 3)
				.part(1, 96, 1, 2, 5, 0).part(1, 96, 1, 1, 6, 0).part(2, 97, 1, 1, 6, 1);
		bits = new Stamp[] {Stamp.of("g. gg", 'g', 0xE3F6F7), Stamp.of("gg .g", 'g', 0x9CC4CB), Stamp.of("pp pp", 'p', 0xE07BFF),
				Stamp.of("p", 'p', 0xF8E2FF)};
		ending = Ending.SHATTER;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		on.rails(4, LEFT - 10, RIGHT + 1, (x, y, row, above) -> on.dot(x, y,
				row == 3 ? above ? 0xE3F6F7 : 0x54757F : row == 0 ? 0x2F4650 : above ? 0x9CC4CB : 0x7199A3));
		// Neck, lip and cork.
		for (int i = 0; i < 16; i++) {
			double h = i < 6 ? 9 - i * .75 : 5;
			int half = round(h);
			for (int j = -half; j < half; j++) {
				on.dot(RIGHT + 1 + i, TOP + 5 + j, j == -half ? 0xE3F6F7 : j > h - 2 ? 0x54757F : j < -h + 3 ? 0x9CC4CB
						: j < 2 ? 0x4C6A74 : 0x3D5761);
			}
		}
		on.box(RIGHT + 12, TOP - 2, 3, 14, 0x9CC4CB);
		on.box(RIGHT + 12, TOP - 2, 3, 1, 0xE3F6F7);
		on.box(RIGHT + 12, TOP + 10, 3, 2, 0x54757F);
		on.box(RIGHT + 15, TOP, 6, 10, 0xB98A5A);
		on.box(RIGHT + 15, TOP, 6, 2, 0xD9AE7C);
		on.box(RIGHT + 15, TOP + 8, 6, 2, 0x86602F);
		on.dot(RIGHT + 17, TOP + 4, 0x86602F);
		on.dot(RIGHT + 19, TOP + 6, 0x86602F);
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		double n = soft(x / 13.0 + t / 1100, y / 4.0 - t / 900);
		int brew = pick(BREW, y / 10.0 + (n - .5) * .5);
		if (n <= .62) {
			return brew;
		}
		double which = soft(x / 30.0 - t / 2400, 7) * 3;
		return mix(brew, which < 1 ? 0x6FCB4A : which < 2 ? 0xC9C9D2 : 0xFF4A55, .55);
	}

	@Override
	double edge(int y, double t, Moment s) {
		return Math.sin(y * .8 + t / 240) * (1.2 + 4 * s.jolt());
	}

	@Override
	void over(Sheet on, double t, Moment s) {
		for (int x = LEFT + 3; x < RIGHT - 3; x++) {
			if (x % 34 < 21) {
				on.dot(x, TOP + 1, 0xFFFFFF, .4);
			}
		}
		Sparks.spray(13, t, 1500, (i, age, u, v) -> {
			double x = LEFT + 4 + u * (SPAN - 10);
			double y = BOTTOM - 2 - age * 9;
			if (x + 3 > LEFT + s.hp) {
				return;
			}
			if (i % 3 != 0) {
				on.dot(x, y, 0xF8E2FF);
				return;
			}
			on.dot(x + 1, y - 1, 0xF8E2FF);
			on.dot(x, y, 0xF8E2FF);
			on.dot(x + 2, y, 0xF8E2FF);
			on.dot(x + 1, y + 1, 0xF8E2FF);
		});
		// Cracks in the glass.
		on.line(LEFT + 1, TOP - 4, LEFT + 9, BOTTOM + 2, 0xE8EEF0);
		on.line(LEFT + 1, TOP + 5, LEFT + 12, TOP - 3, 0xE8EEF0);
		on.line(LEFT + 7, TOP - 1, LEFT + 3, TOP + 6, 0xE8EEF0);
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(7, t, 2200, (i, age, u, v) -> on.dot(RIGHT + 20 + Math.sin(age * 6 + i) * 3, TOP - 1 - age * 16, FUMES[i % 3], 1 - age));
	}

	/** Her three potions go off one after another. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		for (int i = 0; i < POTIONS.length; i++) {
			double q = a * 1.7 - i * .3;
			if (q <= 0 || q >= 1) {
				continue;
			}
			for (int k = 0; k < 5; k++) {
				Sparks.puff(on, BURSTS[i] + Math.cos(k * 1.26 + i) * 15 * q, MIDDLE + Math.sin(k * 1.26 + i) * 13 * q - q * 6,
						4 + 9 * Math.sqrt(q), POTIONS[i], .9 * (1 - q));
			}
			double r = 5 + q * 30;
			for (int k = 0; k < 16; k++) {
				on.dot(BURSTS[i] + Math.cos(k * .39) * r, MIDDLE + Math.sin(k * .39) * r * .8, lit(POTIONS[i], 1.5), 1 - q);
			}
		}
		return 0;
	}
}
