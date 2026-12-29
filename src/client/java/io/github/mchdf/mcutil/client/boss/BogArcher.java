package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.lit;
import static io.github.mchdf.mcutil.client.boss.Tint.pick;

/** 늪의 사수: an arrow with a mossy shaft and a flint head, and mushrooms on it that let out spores. */
final class BogArcher extends Skin {
	private static final int[] WATER = {0xA9CB4B, 0x93B93F, 0x7FA536, 0x6A8D2D, 0x557323};
	private static final int[] CAPS = {92, 131, 210, 221};
	private static final int[] SPORES = {94, 133, 212, 223};
	private static final int[] CLOUDS = {92, 131, 210};
	private static final int[] ARROWS = {5, 50, 13, 58, 20, 44, 9};
	private static final Stamp ARROW_HEAD = Stamp.of("g.. gg. ggg gg. g..", 'g', 0xC9CFD2);

	BogArcher() {
		color = 0xB9DB6A;
		collar = new int[] {0x9A7446, 0x74552F, 0x3E2A18};
		pit = 0x1C2413;
		ghost = 0xE3F0A8;
		headX = 25;
		headY = 29;
		face = new Face(9, 11, 3)
				.from("skeleton/bogged", 64).part(8, 8, 8, 8, 0, 3)
				.part(53, 23, 1, 2, 0, 1).part(53, 23, 1, 2, 1, 1)
				.part(55, 17, 1, 2, 5, 1).part(53, 16, 1, 3, 6, 0).part(53, 16, 1, 3, 7, 0).part(55, 17, 1, 2, 8, 1)
				.from("skeleton/bogged_overlay", 64).part(8, 8, 8, 8, 0, 3);
		bits = new Stamp[] {Stamp.of("rrr .w.", 'r', 0xD8382F, 'w', 0xF6E9DC), Stamp.of("mm. .mm", 'm', 0x8FB544),
				Stamp.of("m", 'm', 0xCFE86A), Stamp.of("tt", 't', 0x74552F)};
		ending = Ending.SNAP;
	}

	private static int wood(int x, int row, boolean above) {
		int color = row == 3 ? above ? 0x9A7446 : 0x4A3420 : row == 0 ? 0x3E2A18 : 0x74552F;
		return rnd(x / 5, row + (above ? 0 : 9)) > .72 ? lit(color, .82) : color;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		on.rails(4, LEFT - 14, RIGHT + 3, (x, y, row, above) -> on.dot(x, y, wood(x, row, above)));
		for (int x = LEFT - 8; x < RIGHT; x++) {
			double moss = soft(x / 9.0, 3);
			if (moss > .5) {
				for (int k = 0; k < 1 + (moss - .5) * 7; k++) {
					on.dot(x, TOP - 4 + k, k == 0 ? 0x8FB544 : 0x5E7D2A);
				}
			}
			double hanging = soft(x / 6.0, 8);
			if (hanging > .6) {
				for (int k = 0; k < (hanging - .6) * 12; k++) {
					on.dot(x, BOTTOM + 3 + k, k > 2 ? 0x4B6622 : 0x6F9230);
				}
			}
		}
		// The binding and the head.
		on.box(RIGHT + 1, TOP - 4, 2, 18, 0xD9C79A);
		on.box(RIGHT + 4, TOP - 4, 1, 18, 0xB39E6C);
		on.box(RIGHT + 3, TOP - 3, 1, 16, 0x5E4526);
		for (int i = 0; i < 17; i++) {
			int half = round(11 - i * .68);
			for (int j = -half; j < half; j++) {
				on.dot(RIGHT + 5 + i, TOP + 5 + j, j < -half + 2 ? 0xC9CFD2 : j < 0 ? 0x99A2A8 : j < half - 2 ? 0x717B82 : 0x4E565C);
			}
		}
		for (int i = 0; i < CAPS.length; i++) {
			int x = CAPS[i];
			int y = TOP - 5 - i % 2;
			int cap = i % 2 == 0 ? 0xC8352E : 0x9A6B47;
			on.box(x + 2, y, 2, 2, 0xE8DCC0);
			on.box(x, y - 2, 6, 2, cap);
			on.box(x + 1, y - 3, 4, 1, lit(cap, 1.25));
			if (i % 2 == 0) {
				on.dot(x + 1, y - 2, 0xF6E9DC);
				on.dot(x + 4, y - 3, 0xF6E9DC);
			}
		}
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		double n = soft(x / 11.0 - t / 900, y / 3.0 + t / 1700);
		return n > .74 ? 0xD5EE7C : pick(WATER, y / 10.0 + (n - .5) * .3);
	}

	@Override
	double edge(int y, double t, Moment s) {
		return Math.sin(y * .9 + t / 210) * (1.3 + 4 * s.jolt());
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(14, t, 2600, (i, age, u, v) -> on.dot(SPORES[i % 4] + Math.sin(age * 5 + i) * 5 + (u - .5) * 8,
				TOP - 8 - age * 14, i % 3 != 0 ? 0xCFE86A : 0xF0F8B8, (1 - age) * .9));
	}

	/** A fan of arrows and a cloud of spores. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		for (int i = 0; i < CLOUDS.length; i++) {
			Sparks.puff(on, CLOUDS[i] + 3, TOP - 9 - a * 8, 5 + Sparks.bell(a) * 11, i % 2 != 0 ? 0x8FB544 : 0xB9DB6A, .8 * (1 - a));
		}
		for (int i = 0; i < ARROWS.length; i++) {
			double way = a * 1.9 - i * .13;
			if (way < 0 || way > 1) {
				continue;
			}
			int x = round(18 + way * 270);
			int y = ARROWS[i] + round((ARROWS[i] - 31) * way * .25);
			on.line(x - 15, y, x, y, 0xB08A58);
			ARROW_HEAD.draw(on, x, y - 2);
			for (int feather = x - 15; feather <= x - 14; feather++) {
				on.dot(feather, y - 1, 0xF1E6D3);
				on.dot(feather, y + 1, 0xF1E6D3);
			}
			for (int k = 0; k < 14; k++) {
				on.dot(x - 17 - k, y, 0xDDF0A0, .6 - k * .04);
			}
		}
		return 0;
	}
}
