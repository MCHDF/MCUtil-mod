package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.lit;

/** 모래 무덤 왕: a tomb of sandstone. The health is sand, its front a slope that grains keep running down. */
final class SandKing extends Skin {
	private static final int[] STONE = {0x8C6F42, 0xCDAE74, 0xDCC08A, 0xF0DCAC};
	private static final Stamp[] GLYPHS = {Stamp.of("b.b .b.", 'b', 0x2F6FB0), Stamp.of("bbb ..b", 'b', 0x2F6FB0),
			Stamp.of(".b. bbb", 'b', 0x2F6FB0), Stamp.of("bb. .bb", 'b', 0x2F6FB0)};

	SandKing() {
		color = 0xF2D184;
		collar = new int[] {0xF0DCAC, 0xD9BC82, 0x8C6F42};
		pit = 0x2A2014;
		ghost = 0xFFF0C4;
		headX = 25;
		headY = 31;
		face = new Face(8, 8, 3).from("zombie/husk", 64).part(8, 8, 8, 8, 0, 0);
		bits = new Stamp[] {Stamp.of("ss ss", 's', 0xD9BC82), Stamp.of("s", 's', 0xFFF0BE), Stamp.of("s", 's', 0xCBA24C),
				Stamp.of("b.b bbb", 'b', 0x2F6FB0), Stamp.of("sss .ss", 's', 0xA5854F)};
		ending = Ending.CRUMBLE;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		on.rails(4, LEFT - 12, RIGHT + 2, (x, y, row, above) -> {
			boolean seam = (x + (above ? 0 : 9)) % 18 == 0;
			int stone = !above && row == 3 ? 0x9A7B4B : STONE[above ? row : 3 - row];
			if (rnd(x, y) > .86) {
				stone = lit(stone, .9);
			}
			on.dot(x, y, seam && row != 0 ? 0x8C6F42 : stone);
		});
		for (int x = LEFT + 6; x < RIGHT - 4; x += 18) {
			GLYPHS[floor(rnd(x) * 4)].draw(on, x, TOP - 3);
		}
		// The steps at the end, with an eye set in gold.
		for (int i = 0; i < 4; i++) {
			int high = 22 - i * 5;
			int x = RIGHT + 2 + i * 5;
			for (int a = 0; a < 5; a++) {
				for (int j = 0; j < high; j++) {
					on.dot(x + a, TOP + 5 - high / 2.0 + j, j < 1 || a == 4 ? 0xF0DCAC : j > high - 3 ? 0xA5854F
							: rnd(x + a, j) > .85 ? 0xC5A568 : 0xD9BC82);
				}
			}
		}
		on.box(RIGHT + 6, TOP + 3, 6, 4, 0x2F6FB0);
		on.box(RIGHT + 8, TOP + 3, 2, 4, 0xFFE08A);
		on.box(RIGHT + 5, TOP + 2, 8, 1, 0xE8B23C);
		on.box(RIGHT + 5, TOP + 7, 8, 1, 0xE8B23C);
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		double n = rnd(floor(x - t / 260), y);
		return n > .93 ? 0xFFF0BE : n > .62 ? 0xEBCB80 : n > .28 ? 0xDDB862 : n > .1 ? 0xCBA24C : 0xB38A3B;
	}

	@Override
	double edge(int y, double t, Moment s) {
		return (y * 1.5 - 9) * (1 + s.jolt() * 1.4);
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		if (s.hp > 6) {
			Sparks.spray(9, t, 900, (i, age, u, v) -> on.dot(LEFT + s.hp - 9 + age * 13 + u * 2, TOP + age * 9, 0xFFE9AE));
		}
		Sparks.spray(8, t, 1500, (i, age, u, v) -> on.dot(LEFT + floor(u * 11) * 18 + 6 + i % 2, BOTTOM + 5 + age * 12, 0xE2C27C, 1 - age));
	}

	/** A sandstorm runs over the bar. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		double strength = Sparks.bell(a);
		for (int i = 0; i < 90; i++) {
			double x = (rnd(i, 1) * 380 + a * (330 + rnd(i, 2) * 220)) % 380 - 50;
			double y = 2 + rnd(i, 3) * 66 + Math.sin(a * 9 + i) * 3;
			double length = 4 + rnd(i, 4) * 13;
			for (int k = 0; k < length; k++) {
				on.dot(x - k, y + round(k * .12), i % 3 != 0 ? 0xEBCB80 : 0xFFF0BE, strength * (.95 - k / length * .7));
			}
		}
		for (int i = 0; i < 7; i++) {
			Sparks.puff(on, -20 + a * 330 - i * 21, TOP + 14 + Math.sin(i * 2) * 14, 9 + i % 3 * 3, 0xC5A568, .5 * strength);
		}
		return 0;
	}
}
