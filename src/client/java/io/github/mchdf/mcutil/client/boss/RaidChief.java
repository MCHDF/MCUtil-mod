package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.lit;
import static io.github.mchdf.mcutil.client.boss.Tint.mix;

/** 약탈단 두목: a raid banner stretched between iron rails and ravager horns. The cloth ripples and frays at the end. */
final class RaidChief extends Skin {
	private static final int[] IRON = {0x34373B, 0x5B6066, 0x757B81, 0x9AA0A5};
	private static final Stamp EMBLEM = Stamp.of("x.......x ..x...x.. .xx...xx. ....x.... .xxxxxxx.", 'x', 0x2A0B0E);

	RaidChief() {
		color = 0xFF9A86;
		collar = new int[] {0x9AA0A5, 0x5B6066, 0x34373B};
		pit = 0x221718;
		ghost = 0xFFD9C8;
		headX = 22;
		headY = 30;
		face = new Face(20, 24, 2).from("illager/ravager", 128).part(16, 16, 16, 20, 2, 2).part(16, 52, 16, 3, 2, 20).part(4, 4, 4, 8, 8, 16);
		horns();
		bits = new Stamp[] {Stamp.of("rr. .rr", 'r', 0xD9453B), Stamp.of("r. rr", 'r', 0x8E1D1D),
				Stamp.of("gG", 'g', 0xF0F2F2, 'G', 0x757B81), Stamp.of("ww .w", 'w', 0xE2D3A8)};
		ending = Ending.BURN;
	}

	/** The ravager's horns point forwards and up, so their lower rows are seen closer together. */
	private void horns() {
		int[] rows = {55, 56, 57, 59, 61, 63, 65, 67, 70, 72};
		for (int y = 0; y < rows.length; y++) {
			face.part(78, rows[y], 2, 1, 0, y).mirrored(78, rows[y], 2, 1, 18, y);
		}
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		double jolt = s.jolt();
		for (int i = 0, x = LEFT + 4; x < RIGHT - 8; i++, x += 13) {
			double length = 6 + Math.sin(t / 330 + i) * .8 + jolt * Math.sin(s.hit / 40 + i * 2) * 3;
			for (int k = 0; k < length; k++) {
				int half = round(5 * (1 - k / length));
				int sway = round(Math.sin(t / 330 + i) * k * .16 + jolt * Math.sin(s.hit / 45 + i) * k * .5);
				for (int a = -half; a <= half; a++) {
					on.dot(x + 5 + a + sway, BOTTOM + 4 + k, a < 0 ? 0xA8302C : 0x7E1F20);
				}
			}
		}
		on.rails(4, LEFT - 14, RIGHT + 3, (x, y, row, above) -> {
			boolean rivet = (x + 4) % 14 < 2 && (row == 1 || row == 2);
			on.dot(x, y, rivet ? row == (above ? 2 : 1) ? 0xF0F2F2 : 0x9BA0A4 : IRON[above ? row : row == 0 ? 1 : 3 - row]);
		});
		for (int side = 1; side >= -1; side -= 2) {
			for (int i = 0; i < 24; i++) {
				double a = i / 24.0;
				double x = RIGHT + 2 + 19 * Math.sin(a * 1.75);
				double y = TOP + 4.5 - side * (2.5 + 13.5 * a * a);
				double r = 4.2 * (1 - a) + .6;
				for (int j = -round(r); j <= r; j++) {
					on.dot(x, y + j, j < -r * .3 ? 0xF0E4CC : j < r * .4 ? 0xCDBB9A : 0x8F7C60);
				}
			}
		}
		on.box(RIGHT, TOP - 5, 4, 20, 0x5B6066);
		on.box(RIGHT, TOP - 5, 1, 20, 0x9AA0A5);
		on.dot(RIGHT + 2, TOP - 3, 0xF0F2F2);
		on.dot(RIGHT + 2, TOP + 12, 0xF0F2F2);
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		double wave = Math.sin(x * .16 - t / 240 + y * .12) * .5 + Math.sin(x * .07 - t / 410) * .5;
		int cloth = mix(0xB3211F, wave > 0 ? 0xF25A47 : 0x741217, Math.abs(wave) * .8);
		return EMBLEM.has((x + 6) % 40, y - 3) ? mix(cloth, 0x2A0B0E, .65) : y == 0 ? lit(cloth, 1.2) : cloth;
	}

	@Override
	double edge(int y, double t, Moment s) {
		return rnd(y, 4) * 7 - 4 + Math.sin(t / 200 + y) * 1.2;
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(5, t, 1700, (i, age, u, v) -> {
			double x = LEFT + s.hp + age * 16;
			double y = TOP + 2 + u * 6 + Math.sin(age * 8 + i) * 2 + age * 5;
			on.dot(x, y, 0xD9453B, 1 - age);
			on.dot(x + 1, y, 0xD9453B, 1 - age);
		});
	}

	/** The beast charges: the whole bar gives a lunge and kicks up dust. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		for (int i = 0; i < 12; i++) {
			double q = a * 1.6 - i * .05;
			if (q > 0 && q < 1) {
				Sparks.puff(on, 40 + i * 20 - q * 22, BOTTOM + 13 + rnd(i, 5) * 8 - q * 10, 3 + q * 9, i % 2 != 0 ? 0x8C7A66 : 0xB09C84, .85 * (1 - q));
			}
		}
		if (a < .7) {
			for (int i = 0; i < 16; i++) {
				double length = 14 + rnd(i, 7) * 40;
				double x = 280 - (a * 2.2 + rnd(i, 8)) % 1 * 320;
				for (int k = 0; k < length; k++) {
					on.dot(x + k, 3 + i * 4, 0xFFD9C8, .5 * (1 - k / length));
				}
			}
		}
		return round(a < .16 ? -3 * a / .16 : a < .3 ? -3 + 8 * (a - .16) / .14 : 5 * Math.exp(-(a - .3) * 9));
	}
}
