package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MIDDLE;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.SPAN;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.pick;

/** 송곳니 대사제: a mouth. The health is the tongue, and a bite runs along the teeth. */
final class FangPriest extends Skin {
	private static final int[] TONGUE = {0xF7738A, 0xEC5D78, 0xDD4A68, 0xC23657};

	FangPriest() {
		color = 0xFFD98A;
		collar = new int[] {0x9C2B45, 0x6E1830, 0x3E0C1C};
		pit = 0x2A0A14;
		ghost = 0xFFE3E0;
		headX = 25;
		headY = 32;
		face = new Face(8, 11, 3).from("illager/evoker", 64).part(8, 8, 8, 10, 0, 0).part(26, 2, 2, 4, 3, 7);
		bits = new Stamp[] {Stamp.of("wwW .wW .w.", 'w', 0xFFF7E6, 'W', 0xC9B08C), Stamp.of("p", 'p', 0xFF8FA0),
				Stamp.of("v. vv", 'v', 0xC9A2FF)};
		ending = Ending.BITE;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		on.rails(6, LEFT - 14, RIGHT + 6, (x, y, row, above) -> on.dot(x, y, row == 0 ? 0x6E1830 : row == 1 ? 0x9C2B45 : row == 2 ? 0xE2B54A
				: row == 5 ? 0x4A4C56 : soft(x / 5.0, above ? 2 : 6) > .55 ? 0x33353D : 0x25262C));
		for (int i = 6; i < 20; i++) {
			int half = round(11 - i * i * .026);
			for (int j = -half; j < half; j++) {
				on.dot(RIGHT + i, TOP + 5 + j, j == -half ? 0x4A4C56 : Math.abs(j) > half - 3 ? 0x2B2D34 : Math.abs(j) > half - 4 ? 0xE2B54A : 0x6E1830);
			}
		}
		on.box(RIGHT + 1, TOP - 1, 14, 12, 0x2A0A14);
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		double wet = (x - t / 16) % 90;
		return y == 1 && wet > 0 && wet < 24 ? 0xFFE9E6 : y == 5 ? 0xB52C4E : soft(x / 3.0, y / 2.0) > .7 ? 0xFF8FA0 : pick(TONGUE, y / 10.0);
	}

	@Override
	double edge(int y, double t, Moment s) {
		double off = y - 4.5 - Math.sin(t / 330) * 1.6;
		return 5 - off * off * .34 - s.jolt() * 4;
	}

	private static void tooth(Sheet on, int x, int wide, int high, boolean above) {
		for (int k = 0; k < high; k++) {
			double half = wide * (1 - (double) k / high) / 2;
			for (int a = (int) -Math.ceil(half); a < half; a++) {
				on.dot(x + a, above ? TOP + k : BOTTOM - 1 - k, k == 0 ? 0xC9B08C : a < 0 ? 0xFFF7E6 : 0xE0CFB0);
			}
		}
	}

	@Override
	void over(Sheet on, double t, Moment s) {
		double bite = t / 5 % 520 - 60;
		for (int i = 0; i < 26; i++) {
			double near = Math.max(0, 1 - Math.abs(4 + i * 8 - bite) / 22);
			int high = 3 + round(Math.max(near * 2.4, s.jolt() * 2.6));
			tooth(on, LEFT + 4 + i * 8, 5, high, true);
			tooth(on, LEFT + 8 + i * 8, 5, high, false);
		}
		tooth(on, RIGHT + 4, 6, 7, true);
		tooth(on, RIGHT + 11, 7, 9, true);
		tooth(on, RIGHT + 7, 6, 8, false);
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(6, t, 1900, (i, age, u, v) -> on.dot(LEFT + u * SPAN, TOP - 8 - age * 10, i % 2 != 0 ? 0xC9A2FF : 0x8E7BB8, .8 * (1 - age)));
	}

	/** Fangs close over the bar one after another, as his spell does. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		for (int i = 0; i < 12; i++) {
			double high = 17 * Math.pow(Sparks.bell(a * 2.3 - i * .1), .6);
			if (high < 1) {
				continue;
			}
			int x = LEFT + 2 + i * 19;
			for (int k = 0; k < high; k++) {
				double half = 6.5 * (1 - (k + 17 - high) / 18);
				for (double j = -half; j < half; j++) {
					int bone = k < 2 ? 0x4A3B33 : j < -half * .25 ? 0xFFF7E6 : j < half * .5 ? 0xE0CFB0 : 0xA98F6C;
					on.dot(x + j, MIDDLE - 19 + k, bone);
					on.dot(x + j + 9, MIDDLE + 19 - k, bone);
				}
			}
		}
		for (int i = 0; i < 18; i++) {
			on.dot(LEFT + rnd(i, 71) * SPAN, 64 - a * 60 * rnd(i, 72), 0xC9A2FF, 1 - a);
		}
		return 0;
	}
}
