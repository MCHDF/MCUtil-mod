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

/** 검은 성의 기사: the bar is his sword, with guard, blade and point. Runes burn along it. */
final class BlackKnight extends Skin {
	private static final int[] BLOOD = {0xA81C3C, 0x961632, 0x7F102A, 0x640B20};
	private static final int[] NICKS = {LEFT + 36, LEFT + 90, LEFT + 150, LEFT + 188};
	private static final Stamp[] RUNES = {Stamp.of("x.x .x. x.x .x. x.x", 'x', 0), Stamp.of("xxx x.. xxx ..x xxx", 'x', 0),
			Stamp.of(".x. xxx .x. .x. xxx", 'x', 0), Stamp.of("xx. .x. .xx .x. xx.", 'x', 0)};

	BlackKnight() {
		color = 0xE9A7B4;
		pit = 0x17131B;
		ghost = 0xFFC9D0;
		headX = 22;
		headY = 31;
		face = new Face(8, 8, 3).from("skeleton/wither_skeleton", 64).part(8, 8, 8, 8, 0, 0);
		bits = new Stamp[] {Stamp.of(".r. rwr .r.", 'r', 0xFF5A6E, 'w', 0xFFFFFF), Stamp.of("kk kk", 'k', 0x15101A),
				Stamp.of("r", 'r', 0xFF5A6E), Stamp.of("gg. .gg", 'g', 0x6C6478)};
		ending = Ending.SMOKE;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		for (int x = LEFT - 2; x < RIGHT + 22; x++) {
			double h = 9.4 - (x < RIGHT ? 0 : (x - RIGHT) * .42);
			int half = round(h);
			for (int j = -half; j < half; j++) {
				on.dot(x, TOP + 5 + j, j < -h + 1.6 ? 0xA79FB2 : j < -h + 3 ? 0x6C6478 : j > h - 2.4 ? 0x2A2530 : j > h - 3.6 ? 0x3F3847
						: x > RIGHT ? j < 0 ? 0x584F63 : 0x3A3342 : 0x4B4456);
			}
		}
		for (int x : NICKS) {
			boolean above = rnd(x) > .5;
			for (int i = 0; i < 3; i++) {
				on.erase(x + i, above ? TOP - 5 : BOTTOM + 3);
			}
			on.erase(x + 1, above ? TOP - 4 : BOTTOM + 2);
		}
		// The guard.
		on.box(LEFT - 9, TOP - 9, 7, 28, 0x4B4456);
		on.box(LEFT - 9, TOP - 9, 1, 28, 0x7B7288);
		on.box(LEFT - 3, TOP - 9, 1, 28, 0x2A2530);
		for (int y = TOP - 10; y <= TOP + 16; y += 26) {
			on.box(LEFT - 12, y, 11, 4, 0x4B4456);
			on.box(LEFT - 12, y, 11, 1, 0xA79FB2);
			on.box(LEFT - 12, y + 3, 11, 1, 0x2A2530);
		}
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		// The runes light up one after another.
		double run = Math.exp(-(((x - t / 9) % 208 + 208) % 208) / 40);
		int u = x % 11;
		if (u > 2 && u < 9 && RUNES[floor(rnd(x / 11, 6) * 4)].has((u - 3) / 2, y - 2)) {
			return mix(0xFF5A6E, 0xFFF0E0, run);
		}
		return y == 0 ? 0xE0506A : mix(pick(BLOOD, y / 10.0 + (soft(x / 9.0 + t / 1500, y / 3.0) - .5) * .3), 0xE0304E, run * .6);
	}

	@Override
	double edge(int y, double t, Moment s) {
		return (4.5 - y) * .9;
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(22, t, 2300, (i, age, u, v) -> {
			double x = LEFT - 6 + u * 235 + Math.sin(age * 5 + i) * 4;
			double y = TOP - 5 - age * 16;
			on.dot(x, y, v > .7 ? 0x9A2238 : 0x15101A, 1 - age);
			if (i % 3 == 0) {
				on.dot(x + 1, y, 0x15101A, 1 - age);
			}
		});
	}

	/** Three cuts through the dark. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		for (int i = 0; i < 16; i++) {
			Sparks.puff(on, 40 + rnd(i, 91) * 220, MIDDLE + (rnd(i, 92) - .5) * 30 - a * 8, 4 + Sparks.bell(a) * 8, 0x15101A, .75 * (1 - a));
		}
		Sparks.slash(on, 70, 4, 176, 60, a * 1.9, 0xFF3A56);
		Sparks.slash(on, 214, 2, 96, 62, a * 1.9 - .3, 0xFF3A56);
		Sparks.slash(on, 40, 40, 268, 22, a * 1.9 - .65, 0xFF3A56);
		return a > .1 && a < .6 ? floor(a * 40) % 2 != 0 ? 2 : -2 : 0;
	}
}
